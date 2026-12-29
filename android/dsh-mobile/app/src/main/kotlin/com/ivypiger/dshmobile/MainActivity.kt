package com.ivypiger.dshmobile

import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private var incomingUrl by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingUrl = extractIncoming(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        setContent {
            val store = remember { ConnectionStore(applicationContext) }
            var currentUrl by rememberSaveable { mutableStateOf(incomingUrl ?: store.load()) }
            var showPairingHint by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(incomingUrl) {
                incomingUrl?.let { url ->
                    if (url != currentUrl) {
                        store.save(url)
                        showPairingHint = !ConnectionUrl.isQrLogin(url)
                        currentUrl = url
                    }
                }
            }

            DshMobileTheme {
                val target = currentUrl
                if (target == null) {
                    ConnectionScreen(
                        initialUrl = store.load().orEmpty(),
                        onConnected = { url ->
                            store.save(url)
                            showPairingHint = !ConnectionUrl.isQrLogin(url)
                            currentUrl = url
                        },
                    )
                } else {
                    WebScreen(
                        url = target,
                        showPairingHint = showPairingHint,
                        onEditConnection = { currentUrl = null },
                        onDisconnect = {
                            store.clear()
                            showPairingHint = false
                            currentUrl = null
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncoming(intent)?.let { incomingUrl = it }
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    private fun extractIncoming(intent: Intent?): String? {
        if (intent == null) return null
        val candidate = when {
            intent.data?.scheme == ConnectionUrl.DEEP_LINK_SCHEME -> intent.data.toString()
            intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true ->
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            else -> null
        }
        return ConnectionUrl.fromIncoming(candidate)
    }
}
