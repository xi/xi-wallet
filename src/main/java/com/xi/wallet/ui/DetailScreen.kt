package com.xi.wallet.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xi.wallet.data.renderBarcode
import com.xi.wallet.data.PKBarcode
import com.xi.wallet.data.PKField
import com.xi.wallet.data.PKPass
import com.xi.wallet.R
import java.time.ZonedDateTime

fun isExpired(pass: PKPass): Boolean {
    val expirationDate = pass.expirationDate ?: return false
    return expirationDate < ZonedDateTime.now()
}

@Composable
fun Field(label: String, value: String?, valueColor: Color = Color.Unspecified) {
    if (value.isNullOrBlank()) return

    Column {
        Text(text = label, style = MaterialTheme.typography.titleSmall)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun BarcodeSection(barcode: PKBarcode) {
    val bitmap = remember(barcode) { renderBarcode(barcode = barcode) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = barcode.message,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio = bitmap.width.toFloat() / bitmap.height),
        )
        if (barcode.altText != null) {
            Text(
                text = barcode.altText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun DeletePassDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(id = R.string.delete)) },
        text = { Text(text = stringResource(id = R.string.delete_confirm)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text(text = stringResource(id = R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = R.string.cancel))
            }
        }
    )
}

@Composable
fun PassDetailScreen(
    pass: PKPass,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    var showDeleteDialog by remember { mutableStateOf(false) }

    PassScaffold(
        title = pass.localize(pass.organizationName),
        icon = pass.icon,
        onBack = onBack,
        overflowItems = {
            DropdownMenuItem(
                text = { Text(text = stringResource(id = R.string.edit)) },
                onClick = onEdit
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(id = R.string.export)) },
                onClick = onExport
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(id = R.string.delete)) },
                onClick = { showDeleteDialog = true }
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            for (barcode in pass.barcodes()) {
                BarcodeSection(barcode = barcode)
            }

            Field(
                label = stringResource(id = R.string.description),
                value = pass.localize(pass.description),
            )
            Field(
                label = stringResource(id = R.string.date),
                value = pass.localize(pass.relevantDate),
            )
            Field(
                label = stringResource(id = R.string.expiration_date),
                value = pass.localize(pass.expirationDate),
                valueColor = if (isExpired(pass = pass)) MaterialTheme.colorScheme.error else Color.Unspecified,
            )

            Spacer(modifier = Modifier.height(8.dp))

            for (field in pass.fields("primaryFields")) {
                Field(label = pass.localize(field.label), value = pass.localize(field))
            }
            for (field in pass.fields("secondaryFields")) {
                Field(label = pass.localize(field.label), value = pass.localize(field))
            }
            for (field in pass.fields("headerFields")) {
                Field(label = pass.localize(field.label), value = pass.localize(field))
            }
            for (field in pass.fields("backFields")) {
                Field(label = pass.localize(field.label), value = pass.localize(field))
            }
            for (field in pass.fields("auxiliaryFields")) {
                Field(label = pass.localize(field.label), value = pass.localize(field))
            }
            for (field in pass.fields("additionalInfoFields")) {
                Field(label = pass.localize(field.label), value = pass.localize(field))
            }
        }
    }

    if (showDeleteDialog) {
        DeletePassDialog(
            onConfirm = {
                showDeleteDialog = false
                onDelete()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}
