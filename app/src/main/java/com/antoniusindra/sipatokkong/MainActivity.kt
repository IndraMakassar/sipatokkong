package com.antoniusindra.sipatokkong

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antoniusindra.sipatokkong.core.auth.SessionManager
import com.antoniusindra.sipatokkong.core.di.ServiceLocator
import com.antoniusindra.sipatokkong.core.push.EXTRA_PUSH_ROUTE
import com.antoniusindra.sipatokkong.ui.SipatokkongMain
import com.antoniusindra.sipatokkong.ui.theme.SipatokkongTheme
import io.github.jan.supabase.auth.handleDeeplinks
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val pendingRoute = MutableStateFlow<String?>(null)
    private val inPasswordRecovery = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)

        val heldFrom = SystemClock.uptimeMillis()
        splash.setKeepOnScreenCondition {
            SystemClock.uptimeMillis() - heldFrom < SPLASH_MAX_HOLD_MS &&
                ServiceLocator.sessionManager.state.value is SessionManager.State.Loading
        }

        enableEdgeToEdge()
        consumeIncomingIntent(intent)
        setContent {
            SipatokkongTheme {
                val route by pendingRoute.collectAsStateWithLifecycle()
                val recovery by inPasswordRecovery.collectAsStateWithLifecycle()
                SipatokkongMain(
                    pendingRoute = route,
                    onRouteConsumed = { pendingRoute.value = null },
                    inPasswordRecovery = recovery,
                    onRecoveryFinished = { inPasswordRecovery.value = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIncomingIntent(intent)
    }

    private fun consumeIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        if (data?.scheme == "sipatokkong" && data.host == "auth") {
            inPasswordRecovery.value = true
            runCatching { ServiceLocator.supabase.handleDeeplinks(intent) }
            // Clear intent data after consuming so configuration changes do not re-trigger recovery.
            setIntent(Intent(this, MainActivity::class.java))
            return
        }
        intent.getStringExtra(EXTRA_PUSH_ROUTE)?.let { pendingRoute.value = it }
    }

    private companion object {
        // Cold-start session + profile resolution takes ~3s; holding up to 5s keeps a single
        // system splash screen instead of flashing a second Compose loading screen at 2s.
        const val SPLASH_MAX_HOLD_MS = 5_000L
    }
}
