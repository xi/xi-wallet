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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.xi.wallet.data.writePass
import com.xi.wallet.data.PassStore
import com.xi.wallet.data.PKPass
import com.xi.wallet.ui.PassDetailScreen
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
    val context = LocalContext.current

    BackHandler(enabled = selectedPass != null) {
        selectedPass = null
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
            pass != null ->
                PassDetailScreen(
                    pass = pass,
                    onBack = { selectedPass = null },
                    onExport = {
                        exportLauncher.launch(
                            input = slugify(pass.description) + ".pkpass"
                        )
                    },
                    onDelete = {
                        store.delete(pass = pass)
                        currentPasses = store.loadAll()
                        selectedPass = null
                    },
                )
            else ->
                PassListScreen(
                    passes = currentPasses,
                    onPassClick = { selectedPass = it },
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
