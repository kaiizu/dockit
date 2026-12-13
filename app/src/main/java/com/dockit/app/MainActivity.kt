package com.dockit.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.dockit.app.ui.nav.DocKitNavHost
import com.dockit.app.ui.text.AppStrings
import com.dockit.app.ui.theme.DocKitTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DocKitTheme {
                DocKitNavHost()
            }
        }
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        if (action != Intent.ACTION_SEND &&
            action != Intent.ACTION_SEND_MULTIPLE &&
            action != Intent.ACTION_VIEW
        ) {
            return
        }
        val uris = extractUris(intent)
        if (uris.isEmpty()) return
        val hints = uris.associateWith { intent.type }
        val container = (application as DocKitApp).container
        lifecycleScope.launch {
            val added = container.incoming.addFromUris(uris, hints)
            if (added > 0) {
                container.incoming.requestOpen()
            } else {
                Toast.makeText(
                    this@MainActivity,
                    AppStrings.translate(
                        this@MainActivity,
                        "No pudimos abrir ese archivo. Prueba a compartirlo como PDF o Word.",
                    ),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractUris(intent: Intent): List<Uri> {
        val result = linkedSetOf<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { result.add(it) }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { result.addAll(it) }
            }
            Intent.ACTION_VIEW -> {
                intent.data?.let { result.add(it) }
            }
        }
        intent.clipData?.let { clip ->
            for (index in 0 until clip.itemCount) {
                clip.getItemAt(index)?.uri?.let { result.add(it) }
            }
        }
        return result.toList()
    }
}
