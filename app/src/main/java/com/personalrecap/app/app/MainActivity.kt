package com.personalrecap.app.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalrecap.app.core.designsystem.RecapTheme
import dagger.hilt.android.AndroidEntryPoint

/** AppCompatActivity (not ComponentActivity) so per-app language works on API 26+. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var externalRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) externalRoute = intent?.getStringExtra(DeepLinks.EXTRA_ROUTE)
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val loaded = prefs
            if (loaded == null) {
                RecapTheme { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) }
            } else {
                RecapTheme(themeMode = loaded.themeMode, dynamicColor = loaded.dynamicColor) {
                    AppNavHost(
                        startOnboarding = !loaded.onboardingDone,
                        externalRoute = externalRoute,
                        onRouteHandled = { externalRoute = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        externalRoute = intent.getStringExtra(DeepLinks.EXTRA_ROUTE)
    }
}
