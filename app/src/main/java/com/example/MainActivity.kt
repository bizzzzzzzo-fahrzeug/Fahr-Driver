package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.core.DeepLinkEvent
import com.example.core.DeepLinkType
import com.example.core.FahrNotificationChannels
import com.example.ui.FahrDriverApp
import com.example.ui.theme.FahrDriverTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class MainActivity : ComponentActivity() {
    private var pendingDeepLink by mutableStateOf<DeepLinkEvent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        val appCheck = FirebaseAppCheck.getInstance()
        val providerFactory = if (BuildConfig.DEBUG) {
            DebugAppCheckProviderFactory.getInstance()
        } else {
            PlayIntegrityAppCheckProviderFactory.getInstance()
        }
        appCheck.installAppCheckProviderFactory(providerFactory)

        FahrNotificationChannels.ensureAll(this)
        pendingDeepLink = extractDeepLink(intent)

        enableEdgeToEdge()
        setContent {
            FahrDriverTheme {
                FahrDriverApp(
                    deepLinkEvent = pendingDeepLink,
                    onDeepLinkConsumed = { pendingDeepLink = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)?.let { pendingDeepLink = it }
    }

    private fun extractDeepLink(intent: Intent?): DeepLinkEvent? {
        val rawType = intent?.getStringExtra(FahrNotificationChannels.EXTRA_DEEP_LINK_TYPE) ?: return null
        val type = DeepLinkType.fromWire(rawType) ?: return null
        val rideId = intent.getStringExtra(FahrNotificationChannels.EXTRA_RIDE_ID)
        return DeepLinkEvent(type = type, rideId = rideId)
    }
}

