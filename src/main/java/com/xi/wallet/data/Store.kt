package com.xi.wallet.data

import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.FileInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONObject

fun readPass(input: InputStream): PKPass {
    var json: JSONObject? = null
    val files = mutableMapOf<String, ByteArray>()

    ZipInputStream(input).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            val bytes = zip.readBytes()
            if (entry.name == "pass.json") {
                json = JSONObject(bytes.decodeToString())
            } else {
                files[entry.name] = bytes
            }
            zip.closeEntry()
            entry = zip.nextEntry
        }
    }

    if (json == null) {
        throw IOException("Not a pkpass file: pass.json is missing")
    }

    return PKPass(json = json, files = files, buildTranslation(files))
}

fun writePass(output: OutputStream, pass: PKPass) {
    ZipOutputStream(output).use { zip ->
        zip.putNextEntry(ZipEntry("pass.json"))
        zip.write(pass.toJsonString().toByteArray())
        zip.closeEntry()

        pass.files.forEach { (name, bytes) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }
    }
}

class PassStore(private val directory: File) {
    fun loadAll(): List<PKPass> =
        directory
            .listFiles { file -> file.extension == "zip" }
            .orEmpty()
            .mapNotNull { file ->
                try {
                    readPass(FileInputStream(file))
                } catch (e: Exception) {
                    null
                }
            }

    fun store(pass: PKPass) {
        directory.mkdirs()
        val file = File(directory, "${pass.id}.zip")
        writePass(FileOutputStream(file), pass)
    }

    fun delete(pass: PKPass) {
        File(directory, "${pass.id}.zip").delete()
    }
}
