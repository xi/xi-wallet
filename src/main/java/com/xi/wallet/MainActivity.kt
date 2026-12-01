package com.xi.wallet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.xi.wallet.data.PassStore
import com.xi.wallet.data.PKPass
import com.xi.wallet.ui.PassDetailScreen
import com.xi.wallet.ui.PassListScreen
import java.io.File

@Composable
fun AppContent(store: PassStore, passes: List<PKPass>) {
    var currentPasses by remember { mutableStateOf(passes) }
    var selectedPass by remember { mutableStateOf<PKPass?>(null) }

    BackHandler(enabled = selectedPass != null) {
        selectedPass = null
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
