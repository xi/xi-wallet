package com.xi.wallet.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp

@Composable
fun PassIcon(icon: ByteArray, size: Dp) {
    val bitmap = remember(icon) { BitmapFactory.decodeByteArray(icon, 0, icon.size)?.asImageBitmap() } ?: return

    Image(
        bitmap = bitmap,
        contentDescription = null,
        modifier = Modifier.size(size)
    )
}
