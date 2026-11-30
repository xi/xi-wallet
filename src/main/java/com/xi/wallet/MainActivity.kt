package com.xi.wallet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.xi.wallet.data.PassStore
import com.xi.wallet.data.PKPass
import java.io.File

@Composable
fun AppContent(store: PassStore, passes: List<PKPass>) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    ) {
        Text(text = "Hello World!")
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
