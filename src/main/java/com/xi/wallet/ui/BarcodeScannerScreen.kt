package com.xi.wallet.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.xi.wallet.R
import com.xi.wallet.data.PKBarcodeFormat
import com.xi.wallet.data.PKBarcode
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private val SCANNED_FORMATS =
    mapOf(
        Barcode.FORMAT_QR_CODE to PKBarcodeFormat.QR,
        Barcode.FORMAT_AZTEC to PKBarcodeFormat.AZTEC,
        Barcode.FORMAT_PDF417 to PKBarcodeFormat.PDF417,
        Barcode.FORMAT_CODE_39 to PKBarcodeFormat.CODE39,
        Barcode.FORMAT_CODE_128 to PKBarcodeFormat.CODE128,
        Barcode.FORMAT_CODABAR to PKBarcodeFormat.CODABAR,
        Barcode.FORMAT_EAN_13 to PKBarcodeFormat.EAN13,
        Barcode.FORMAT_ITF to PKBarcodeFormat.I2OF5,
    )

private const val ANALYSIS_WIDTH = 1920
private const val ANALYSIS_HEIGHT = 1080

private data class DecodedMessage(val message: String, val encoding: String)

private fun handleImage(
    imageProxy: ImageProxy,
    scanner: BarcodeScanner,
    detected: AtomicBoolean,
    onBarcode: (barcode: PKBarcode) -> Unit,
    mainExecutor: Executor,
) {
    if (detected.get()) {
        imageProxy.close()
        return
    }
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }
    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
    scanner.process(inputImage)
        .addOnSuccessListener { barcodes ->
            if (detected.get()) {
                imageProxy.close()
                return@addOnSuccessListener
            }
            val barcode =
                barcodes.asSequence()
                    .mapNotNull { candidate ->
                        val format = SCANNED_FORMATS[candidate.format] ?: return@mapNotNull null
                        val rawBytes = candidate.rawBytes ?: return@mapNotNull null
                        // ISO-8859-1 can encode arbitrary bytes
                        PKBarcode(
                            format = format,
                            message = String(rawBytes, Charsets.ISO_8859_1),
                            messageEncoding = "iso-8859-1",
                        )
                    }
                    .firstOrNull()
            if (barcode != null) {
                mainExecutor.execute {
                    if (detected.compareAndSet(false, true)) {
                        onBarcode(barcode)
                    }
                }
            }
            imageProxy.close()
        }
        .addOnFailureListener { imageProxy.close() }
}

@Composable
fun CameraPreview(
    onBarcode: (barcode: PKBarcode) -> Unit,
    onCameraChange: (Camera) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val detected = remember { AtomicBoolean(false) }

    DisposableEffect(previewView) {
        val executor = Executors.newSingleThreadExecutor()
        val configuredFormats = SCANNED_FORMATS.keys.toIntArray()
        val options =
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(configuredFormats.first(), *configuredFormats.drop(1).toIntArray())
                .build()
        val scanner: BarcodeScanner = BarcodeScanning.getClient(options)
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var boundCamera: Camera? = null

        providerFuture.addListener(
            {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val analysis =
                    ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .setResolutionSelector(
                            ResolutionSelector.Builder()
                                .setResolutionStrategy(
                                    ResolutionStrategy(
                                        Size(ANALYSIS_WIDTH, ANALYSIS_HEIGHT),
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                    )
                                )
                                .build()
                        )
                        .build()

                analysis.setAnalyzer(executor) { imageProxy ->
                    handleImage(
                        imageProxy = imageProxy,
                        scanner = scanner,
                        detected = detected,
                        onBarcode = onBarcode,
                        mainExecutor = context.mainExecutor,
                    )
                }

                provider.unbindAll()
                val bound = provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                boundCamera = bound
                onCameraChange(bound)
            },
            context.mainExecutor
        )

        previewView.setOnTouchListener { view, event ->
            if (event.action != MotionEvent.ACTION_UP) return@setOnTouchListener true
            if (view.width <= 0 || view.height <= 0) return@setOnTouchListener true
            val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
            boundCamera?.cameraControl
                ?.startFocusAndMetering(FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF).build())
            true
        }

        onDispose {
            runCatching { providerFuture.get().unbindAll() }
            scanner.close()
            executor.shutdown()
            previewView.setOnTouchListener(null)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
    }
}

@Composable
fun BarcodeScannerScreen(onBarcode: (barcode: PKBarcode) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(value = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var camera by remember { mutableStateOf<Camera?>(null) }

    val permissionLauncher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.RequestPermission()) { result ->
            granted = result
        }

    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    PassScaffold(
        title = stringResource(id = R.string.scan),
        onBack = onCancel,
    ) {
        if (granted) {
            CameraPreview(
                onBarcode = onBarcode,
                onCameraChange = { camera = it },
            )
        } else {
            Text(
                text = stringResource(id = R.string.camera_permission_required),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
