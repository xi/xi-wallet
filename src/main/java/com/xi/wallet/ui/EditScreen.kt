package com.xi.wallet.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xi.wallet.R
import com.xi.wallet.data.PKBarcode
import com.xi.wallet.data.PKPass
import com.xi.wallet.data.renderBarcode
import com.xi.wallet.data.toJson
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.ZonedDateTime

private const val MAX_ICON_SIZE = 512

private fun normalizeIcon(bytes: ByteArray): ByteArray? = runCatching {
    val source = ImageDecoder.createSource(bytes)
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val largest = maxOf(info.size.width, info.size.height)
        if (largest > MAX_ICON_SIZE) {
            val scale = MAX_ICON_SIZE.toFloat() / largest
            decoder.setTargetSize(
                (info.size.width * scale).toInt(),
                (info.size.height * scale).toInt(),
            )
        }
    }
    ByteArrayOutputStream().use { output ->
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        output.toByteArray()
    }
}.getOrNull()

private fun <T> List<T>.removedAt(index: Int): List<T> =
    filterIndexed { i, _ -> i != index }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, timestamp: ZonedDateTime?, onTimestampChange: (ZonedDateTime?) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }

    val text = if (timestamp == null) "" else timestamp.format(DateTimeFormatter.ISO_LOCAL_DATE)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), MaterialTheme.shapes.small)
            .clickable { showPicker = true }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (text.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface
        )
    }

    if (showPicker) {
        val initialDate = timestamp?.toLocalDate()?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialDate)

        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val date = datePickerState.selectedDateMillis
                            ?.let { millis -> Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate() }
                            ?.atStartOfDay(ZoneId.systemDefault())
                        onTimestampChange(date)
                        showPicker = false
                    }
                ) {
                    Text(text = stringResource(id = R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onTimestampChange(null)
                        showPicker = false
                    }
                ) {
                    Text(text = stringResource(id = R.string.clear))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun BarcodeRow(barcode: PKBarcode, onRemove: () -> Unit) {
    val bitmap = remember(barcode) { renderBarcode(barcode = barcode) }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (bitmap != null) {
            Box {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = barcode.message,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio = bitmap.width.toFloat() / bitmap.height)
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close),
                        contentDescription = stringResource(id = R.string.remove)
                    )
                }
            }
        }
        if (barcode.altText != null) {
            Text(
                text = barcode.altText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun BarcodesSection(barcodes: List<PKBarcode>, onAddBarcode: () -> Unit, onRemoveBarcode: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(id = R.string.barcodes),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onAddBarcode) {
            Icon(
                painter = painterResource(id = R.drawable.ic_add),
                contentDescription = stringResource(id = R.string.add)
            )
        }
    }

    if (barcodes.isEmpty()) {
        Text(
            text = stringResource(id = R.string.no_barcodes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    barcodes.forEachIndexed { index, barcode ->
        key(index) {
            BarcodeRow(barcode = barcode, onRemove = { onRemoveBarcode(index) })
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
fun MainSection(
    draft: PKPass,
    onDraftChange: (PKPass) -> Unit,
) {
    OutlinedTextField(
        value = draft.description,
        onValueChange = { value -> onDraftChange(draft.put("description", value)) },
        label = { Text(text = stringResource(id = R.string.description)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    OutlinedTextField(
        value = draft.organizationName,
        onValueChange = { value -> onDraftChange(draft.put("organizationName", value)) },
        label = { Text(text = stringResource(id = R.string.organization)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    DateField(
        label = stringResource(id = R.string.date),
        timestamp = draft.relevantDate,
        onTimestampChange = { timestamp -> onDraftChange(draft.put("relevantDate", timestamp?.toJson())) }
    )

    DateField(
        label = stringResource(id = R.string.expiration_date),
        timestamp = draft.expirationDate,
        onTimestampChange = { timestamp -> onDraftChange(draft.put("expirationDate", timestamp?.toJson())) }
    )

    OutlinedTextField(
        value = draft.serialNumber,
        onValueChange = { value -> onDraftChange(draft.put("serialNumber", value)) },
        label = { Text(text = stringResource(id = R.string.serial_number)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
fun IconSection(icon: ByteArray?, onIconChange: (ByteArray) -> Unit, onIconRemove: () -> Unit) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { input -> input.readBytes() } }
            .getOrNull()
            ?.let { picked -> normalizeIcon(bytes = picked) }

        if (bytes != null) {
            onIconChange(bytes)
        } else {
            Toast.makeText(context, R.string.icon_invalid, Toast.LENGTH_SHORT).show()
        }
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.icon),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            if (icon != null) {
                IconButton(onClick = onIconRemove) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close),
                        contentDescription = stringResource(id = R.string.remove)
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable { picker.launch("image/*") }
                ) {
                    PassIcon(icon = icon, size = 64.dp)
                }
            } else {
                Surface(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { picker.launch("image/*") },
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {}
            }
        }
    }
}

@Composable
fun PassEditScreen(
    draft: PKPass,
    onDraftChange: (PKPass) -> Unit,
    onSave: (PKPass) -> Unit,
    onCancel: () -> Unit,
    onAddBarcode: () -> Unit,
) {
    PassScaffold(
        title = stringResource(id = R.string.edit),
        onBack = onCancel,
        actions = {
            TextButton(
                onClick = { if (draft.isValid()) onSave(draft) },
                enabled = draft.isValid()
            ) {
                Text(text = stringResource(id = R.string.save))
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BarcodesSection(
                barcodes = draft.barcodes(),
                onAddBarcode = onAddBarcode,
                onRemoveBarcode = { index ->
                    onDraftChange(draft.setBarcodes(draft.barcodes().removedAt(index = index)))
                },
            )

            MainSection(draft = draft, onDraftChange = onDraftChange)

            IconSection(
                icon = draft.icon,
                onIconChange = { icon -> onDraftChange(draft.setIcon(icon)) },
                onIconRemove = { onDraftChange(draft.setIcon(null)) },
            )
        }
    }
}

