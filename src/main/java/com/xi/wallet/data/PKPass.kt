// https://developer.apple.com/documentation/walletpasses

package com.xi.wallet.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle

enum class PKPassType(val value: String) {
    BOARDING_PASS("boardingPass"),
    COUPON("coupon"),
    EVENT_TICKET("eventTicket"),
    STORE_CARD("storeCard"),
    GENERIC("generic")
}

enum class PKBarcodeFormat(val value: String) {
    QR("PKBarcodeFormatQR"),
    PDF417("PKBarcodeFormatPDF417"),
    AZTEC("PKBarcodeFormatAztec"),
    CODE128("PKBarcodeFormatCode128"),
    CODE39("PKBarcodeFormatCode39"),
    CODABAR("PKBarcodeFormatCodabar"),
    EAN13("PKBarcodeFormatEAN13"),
    I2OF5("PKBarcodeFormatI2of5")
}

enum class PKDateStyle(val value: String) {
    NONE("PKDateStyleNone"),
    SHORT("PKDateStyleShort"),
    MEDIUM("PKDateStyleMedium"),
    LONG("PKDateStyleLong"),
    FULL("PKDateStyleFull");

    fun dateFormatStyle(): FormatStyle? = when (this) {
        SHORT -> FormatStyle.SHORT
        MEDIUM -> FormatStyle.MEDIUM
        LONG -> FormatStyle.LONG
        FULL -> FormatStyle.FULL
        NONE -> null
    }

    companion object {
        fun from(value: String?): PKDateStyle? = entries.firstOrNull { it.value == value }
    }
}

enum class PKNumberStyle(val value: String) {
    DECIMAL("PKNumberStyleDecimal"),
    PERCENT("PKNumberStylePercent"),
    SCIENTIFIC("PKNumberStyleScientific"),
    SPELL_OUT("PKNumberStyleSpellOut");

    companion object {
        fun from(value: String?): PKNumberStyle? = entries.firstOrNull { it.value == value }
    }
}

private fun deepCopyJSONValue(value: Any?): Any? = when (value) {
    is JSONObject -> value.deepCopy()
    is JSONArray -> {
        val copy = JSONArray()
        for (index in 0 until value.length()) {
            copy.put(index, deepCopyJSONValue(value.get(index)))
        }
        copy
    }
    else -> value
}

internal fun JSONObject.deepCopy(): JSONObject {
    val copy = JSONObject()
    for (key in keys()) {
        copy.put(key, deepCopyJSONValue(get(key)))
    }
    return copy
}

private fun JSONObject.putOrRemove(name: String, value: Any?) {
    if (value == null) {
        remove(name)
    } else {
        put(name, value)
    }
}

private fun JSONObject.optDateTime(name: String): ZonedDateTime? {
    val value = opt(name) as? String ?: return null
    try {
        return ZonedDateTime.parse(value, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    } catch (e: DateTimeParseException) {
        return null
    }
}

fun ZonedDateTime.toJson(): String =
    format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

data class PKField(
    val label: String,
    val value: Any?,
    val dateStyle: PKDateStyle? = null,
    val timeStyle: PKDateStyle? = null,
    val numberStyle: PKNumberStyle? = null,
    val currencyCode: String? = null,
) {
    companion object {
        fun fromJson(json: JSONObject): PKField {
            return PKField(
                label = json.optString("label") ?: json.getString("key"),
                value = json.optDateTime("value") ?: json.opt("value"),
                dateStyle = PKDateStyle.from(json.opt("dateStyle") as? String),
                timeStyle = PKDateStyle.from(json.opt("timeStyle") as? String),
                numberStyle = PKNumberStyle.from(json.opt("numberStyle") as? String),
                currencyCode = json.opt("currencyCode") as? String,
            )
        }
    }
}

data class PKBarcode(
    val format: PKBarcodeFormat,
    val message: String,
    val messageEncoding: String,
    val altText: String? = null,
) {
    fun toJson(): JSONObject =
        JSONObject()
            .put("format", format.value)
            .put("message", message)
            .put("messageEncoding", messageEncoding)
            .putOpt("altText", altText)

    companion object {
        fun fromJson(json: JSONObject): PKBarcode {
            val formatValue = json.getString("format")
            val format = PKBarcodeFormat.entries.first { it.value == formatValue }
            return PKBarcode(
                format = format,
                message = json.getString("message"),
                messageEncoding = json.getString("messageEncoding"),
                altText = json.opt("altText") as? String,
            )
        }
    }
}

class PKPass(val json: JSONObject, val files: Map<String, ByteArray> = emptyMap()) {
    val icon: ByteArray? get() = files["icon.png"]
    fun setIcon(value: ByteArray?): PKPass =
        PKPass(json, value?.let { files + ("icon.png" to it) } ?: files - "icon.png")
    fun toJsonString(): String = json.toString()

    val description: String get() = json.optString("description")
    val organizationName: String get() = json.optString("organizationName")
    val passTypeIdentifier: String get() = json.optString("passTypeIdentifier")
    val serialNumber: String get() = json.optString("serialNumber")
    val teamIdentifier: String get() = json.optString("teamIdentifier")
    val expirationDate: ZonedDateTime? get() = json.optDateTime("expirationDate")
    val relevantDate: ZonedDateTime? get() = json.optDateTime("relevantDate")

    fun isValid(): Boolean =
        description.isNotBlank()
        && organizationName.isNotBlank()
        && serialNumber.isNotBlank()
        && teamIdentifier.isNotBlank()

    val id: String get() = "${passTypeIdentifier}:${serialNumber}"

    fun put(name: String, value: Any?): PKPass =
        PKPass(json.deepCopy().apply { putOrRemove(name, value) }, files)

    val passType: PKPassType get() = PKPassType.entries.firstOrNull {
        json.has(it.value)
    } ?: error("No pass type found")

    fun fields(group: String): List<PKField> {
        val array = json.getJSONObject(passType.value).optJSONArray(group) ?: return emptyList()
        return (0 until array.length()).map {
            index -> PKField.fromJson(array.getJSONObject(index))
        }
    }

    fun barcodes(): List<PKBarcode> {
        val array = json.optJSONArray("barcodes")
        if (array != null) {
            return (0 until array.length()).map {
                index -> PKBarcode.fromJson(array.getJSONObject(index))
            }
        }

        val barcode = json.optJSONObject("barcode")
        return if (barcode != null) listOf(PKBarcode.fromJson(barcode)) else emptyList()
    }

    fun setBarcodes(value: List<PKBarcode>): PKPass {
        val copy = json.deepCopy()
        val array = JSONArray()
        value.forEach { barcode -> array.put(barcode.toJson()) }
        copy.put("barcodes", array)
        copy.remove("barcode")
        return PKPass(copy, files)
    }
}
