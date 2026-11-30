package com.xi.wallet.data

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.xi.wallet.data.PKBarcodeFormat

private const val ONE_DIMENSIONAL_WIDTH = 600
private const val ONE_DIMENSIONAL_HEIGHT = 200
private const val TWO_DIMENSIONAL_SIZE = 512

val ONE_DIMENSIONAL_FORMATS =
    setOf(
        BarcodeFormat.CODE_39,
        BarcodeFormat.CODE_93,
        BarcodeFormat.CODE_128,
        BarcodeFormat.EAN_8,
        BarcodeFormat.EAN_13,
        BarcodeFormat.ITF,
        BarcodeFormat.UPC_A,
        BarcodeFormat.UPC_E,
        BarcodeFormat.RSS_14,
        BarcodeFormat.RSS_EXPANDED
    )

private val TWO_DIMENSIONAL_FORMATS =
    mapOf(
        "QR" to BarcodeFormat.QR_CODE,
        "AZTEC" to BarcodeFormat.AZTEC,
        "PDF417" to BarcodeFormat.PDF_417,
        "DATAMATRIX" to BarcodeFormat.DATA_MATRIX
    )

private val ONE_DIMENSIONAL_BY_NAME =
    ONE_DIMENSIONAL_FORMATS.associateBy { format -> format.name.replace("_", "") }

fun barcodeFormat(format: PKBarcodeFormat): BarcodeFormat? {
    val name = format.value.removePrefix("PKBarcodeFormat").uppercase().replace("_", "")

    return TWO_DIMENSIONAL_FORMATS[name] ?: ONE_DIMENSIONAL_BY_NAME[name]
}

fun BitMatrix.toBitmap(): Bitmap {
    val pixels = IntArray(width * height)

    for (y in 0 until height) {
        val rowOffset = y * width
        for (x in 0 until width) {
            pixels[rowOffset + x] = if (get(x, y)) Color.BLACK else Color.WHITE
        }
    }

    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

fun renderBarcode(barcode: PKBarcode): Bitmap? {
    val format = barcodeFormat(format = barcode.format) ?: return null
    if (barcode.message.isEmpty()) return null

    val oneDimensional = format in ONE_DIMENSIONAL_FORMATS
    val width = if (oneDimensional) ONE_DIMENSIONAL_WIDTH else TWO_DIMENSIONAL_SIZE
    val height = if (oneDimensional) ONE_DIMENSIONAL_HEIGHT else TWO_DIMENSIONAL_SIZE
    val hints =
        if (barcode.messageEncoding.isEmpty()) {
            emptyMap()
        } else {
            mapOf(EncodeHintType.CHARACTER_SET to barcode.messageEncoding)
        }

    val matrix = runCatching {
        MultiFormatWriter().encode(barcode.message, format, width, height, hints)
    }.getOrNull()

    return matrix?.toBitmap()
}
