package com.xi.wallet

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.xi.wallet.data.readPass
import com.xi.wallet.data.writePass
import com.xi.wallet.data.PassStore
import com.xi.wallet.data.PKBarcode
import com.xi.wallet.data.PKPass
import com.xi.wallet.ui.BarcodeScannerScreen
import com.xi.wallet.ui.PassDetailScreen
import com.xi.wallet.ui.PassEditScreen
import com.xi.wallet.ui.PassListScreen
import java.io.File
import java.io.IOException

private const val PKPASS_MIME_TYPE = "application/vnd.apple.pkpass"

fun slugify(s: String): String =
    s.replace(Regex("[^A-Za-z0-9._-]"), "_")

@Composable
fun AppContent(store: PassStore, passes: List<PKPass>) {
    var currentPasses by remember { mutableStateOf(passes) }
    var selectedPass by remember { mutableStateOf<PKPass?>(null) }
    var draft by remember { mutableStateOf<PKPass?>(null) }
    var editing by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<PKPass?>(null) }
    val context = LocalContext.current

    fun discardEdit() {
        draft = null
        editing = false
        if (creating) selectedPass = null
        creating = false
        dirty = false
    }

    BackHandler(enabled = selectedPass != null || editing || scanning) {
        when {
            scanning -> scanning = false
            editing && dirty -> showDiscardDialog = true
            editing -> discardEdit()
            else -> selectedPass = null
        }
    }

    val importLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot read $uri")

        runCatching { readPass(input = input) }
            .onSuccess { pass ->
                if (currentPasses.any { it.id == pass.id }) {
                    pendingImport = pass
                } else {
                    store.store(pass = pass)
                    currentPasses = store.loadAll()
                    selectedPass = pass
                }
            }
            .onFailure { error ->
                Toast.makeText(context, error.message, Toast.LENGTH_LONG).show()
            }
    }

    val exportLauncher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.CreateDocument(mimeType = PKPASS_MIME_TYPE)) { uri ->
            val pass = selectedPass
            if (uri == null || pass == null) return@rememberLauncherForActivityResult
            val output = context.contentResolver.openOutputStream(uri) ?: throw IOException("Cannot write $uri")

            runCatching { writePass(output = output, pass = pass) }
                .onSuccess {
                    Toast.makeText(context, R.string.export_success, Toast.LENGTH_SHORT).show()
                }
                .onFailure { error ->
                    Toast.makeText(context, error.message, Toast.LENGTH_LONG).show()
                }
        }

    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    ) {
        val pass = selectedPass
        when {
            pass != null && editing && scanning ->
                BarcodeScannerScreen(
                    onBarcode = { barcode ->
                        val edited = draft ?: pass
                        draft = edited.setBarcodes(edited.barcodes() + barcode)
                        dirty = true
                        scanning = false
                    },
                    onCancel = { scanning = false }
                )
            pass != null && editing && !scanning ->
                PassEditScreen(
                    draft = draft ?: pass,
                    onDraftChange = { draft = it; dirty = true },
                    onSave = { saved ->
                        store.store(pass = saved)
                        currentPasses = store.loadAll()
                        selectedPass = saved
                        draft = null
                        editing = false
                        creating = false
                        dirty = false
                    },
                    onCancel = {
                        if (dirty) showDiscardDialog = true else discardEdit()
                    },
                    onAddBarcode = { scanning = true }
                )
            pass != null && !editing ->
                PassDetailScreen(
                    pass = pass,
                    onBack = { selectedPass = null },
                    onEdit = {
                        creating = false
                        draft = pass
                        editing = true
                        dirty = false
                    },
                    onExport = {
                        exportLauncher.launch(
                            input = slugify(pass.description) + ".pkpass"
                        )
                    },
                    onDelete = {
                        store.delete(pass = pass)
                        currentPasses = store.loadAll()
                        selectedPass = null
                        draft = null
                    },
                )
            else ->
                PassListScreen(
                    passes = currentPasses,
                    onPassClick = { selectedPass = it },
                    onImportClick = { importLauncher.launch(arrayOf("*/*")) },
                    onCreateClick = {
                        creating = true
                        selectedPass = PKPass()
                        draft = null
                        editing = true
                        dirty = false
                    },
                )
        }

        if (showDiscardDialog) {
            AlertDialog(
                onDismissRequest = { showDiscardDialog = false },
                title = { Text(text = stringResource(id = R.string.discard_changes_title)) },
                text = { Text(text = stringResource(id = R.string.discard_changes_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDiscardDialog = false
                            discardEdit()
                        }
                    ) {
                        Text(text = stringResource(id = R.string.discard))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDiscardDialog = false }) {
                        Text(text = stringResource(id = R.string.keep_editing))
                    }
                }
            )
        }

        if (pendingImport != null) {
            AlertDialog(
                onDismissRequest = {
                    pendingImport = null
                },
                title = { Text(text = stringResource(id = R.string.import_conflict_title)) },
                text = { Text(text = stringResource(id = R.string.import_conflict_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val pass = pendingImport
                            pendingImport = null
                            if (pass != null) {
                                store.store(pass = pass)
                                currentPasses = store.loadAll()
                                selectedPass = pass
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text(text = stringResource(id = R.string.overwrite))
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        pendingImport = null
                    }) {
                        Text(text = stringResource(id = R.string.cancel))
                    }
                }
            )
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dir = getExternalFilesDir(null) ?: filesDir
        val store = PassStore(directory = File(dir, "passes"))

        setContent {
            AppContent(store = store, passes = store.loadAll())
        }
    }
}
