package com.example.jadwal

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.boot.BootState
import com.example.jadwal.boot.BootViewModel
import com.example.jadwal.boot.JadwalApplication
import com.example.jadwal.data.FileIntake
import com.example.jadwal.deeplink.DeeplinkParser
import com.example.jadwal.ui.nav.JadwalNavHost
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalTheme
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val container: AppContainer
        get() = (application as JadwalApplication).container

    private val bootViewModel: BootViewModel by viewModels {
        BootViewModel.factory(container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        splash.setKeepOnScreenCondition {
            bootViewModel.state.value is BootState.Loading
        }

        setContent {
            val bootState by bootViewModel.state.collectAsStateWithLifecycle()
            val themeMode by container.settingsRepository.themeMode.collectAsStateWithLifecycle()
            val accent by container.settingsRepository.accent.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            JadwalTheme(darkTheme = darkTheme, accent = accent) {
                when (val state = bootState) {
                    BootState.Loading -> BootSurface()
                    is BootState.Ready -> JadwalNavHost(
                        container = container,
                        startOnHome = state.startOnHome,
                    )
                    is BootState.Failed -> BootFailure(state.message, bootViewModel::retry)
                }
            }
        }

        // A recreated Activity is handed the same intent again; do not queue it twice.
        if (savedInstanceState == null) handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val appContext = applicationContext
        container.appScope.launch {
            val raw = withContext(Dispatchers.IO) {
                FileIntake.read(intent, appContext.contentResolver)
            } ?: return@launch
            val inbound = withContext(Dispatchers.Default) { DeeplinkParser.parse(raw) } ?: return@launch
            container.deeplinkBus.offer(raw, inbound)
        }
    }
}

@Composable
private fun BootSurface() {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = JadwalType.editorialTitle,
                color = MaterialTheme.jadwalColors.textPrimary,
            )
        }
    }
}

@Composable
private fun BootFailure(message: String, onRetry: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(Dimens.Space.xl),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space.base, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = JadwalType.editorialTitle,
                color = MaterialTheme.jadwalColors.textPrimary,
            )
            Text(
                text = message,
                style = JadwalType.body,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onRetry) {
                Text("Try again")
            }
        }
    }
}
