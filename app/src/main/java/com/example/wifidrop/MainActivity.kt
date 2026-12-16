package com.example.wifidrop

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import android.content.res.Configuration
import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {

    private var incomingShareEventId: Long? = null
    private var downloadsRequest by mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Disable saved task screenshots; live launcher transitions remain controlled by Android.
            setRecentsScreenshotEnabled(false)
        }
        applySystemBarContrast()
        incomingShareEventId = IncomingShareBus.publishFromIntent(
            intent, savedInstanceState?.getLong(SHARE_DELIVERY_KEY)?.takeIf { it > 0L }
        )
        downloadsRequest = savedInstanceState?.getLong(DOWNLOADS_DELIVERY_KEY)
            ?: if (intent.action == OPEN_RECEIVED_FILES) 1L else 0L
        setContent {
            QetaraAppShell(downloadsRequest)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == OPEN_RECEIVED_FILES) downloadsRequest++
        incomingShareEventId = IncomingShareBus.publishFromIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        incomingShareEventId?.let { outState.putLong(SHARE_DELIVERY_KEY, it) }
        outState.putLong(DOWNLOADS_DELIVERY_KEY, downloadsRequest)
        super.onSaveInstanceState(outState)
    }

    companion object {
        private const val DOWNLOADS_DELIVERY_KEY = "qetara.downloadsDelivery"
        private const val OPEN_RECEIVED_FILES = "io.github.intelognatanael.qetara.action.OPEN_RECEIVED_FILES"

        internal fun receivedFilesIntent(context: Context): Intent = Intent(context, MainActivity::class.java)
            .setAction(OPEN_RECEIVED_FILES)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)

        private const val SHARE_DELIVERY_KEY = "qetara.incomingShareDelivery"
    }

    private fun applySystemBarContrast() {
        val isDarkTheme = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDarkTheme
            isAppearanceLightNavigationBars = !isDarkTheme
        }
    }
}
