package com.joont.loseweight

import android.graphics.Color as AndroidColor
import android.Manifest
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import com.joont.loseweight.data.ThemeMode
import com.joont.loseweight.ui.LoseWeightRoot
import com.joont.loseweight.ui.LoseWeightViewModel
import com.joont.loseweight.ui.ai.AiAssistantViewModel
import com.joont.loseweight.ui.SplashScreen
import com.joont.loseweight.ui.theme.Green900
import com.joont.loseweight.ui.theme.DarkLwColors
import com.joont.loseweight.ui.theme.LightLwColors
import com.joont.loseweight.ui.theme.LoseWeightTheme

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: LoseWeightViewModel
    private lateinit var aiViewModel: AiAssistantViewModel
    private val requestStepPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onStepPermissionResult(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val app = application as LoseWeightApp
        viewModel = ViewModelProvider(
            this,
            LoseWeightViewModel.Factory(
                app.container.repository,
                app.container.updateRepository,
                app.container.updateWorkController,
                app.container.stepSensorSource,
                app.container.diagnostics,
            ),
        )[LoseWeightViewModel::class.java]
        aiViewModel = ViewModelProvider(
            this,
            AiAssistantViewModel.Factory(app.container.aiRepository, app.container.diagnostics),
        )[AiAssistantViewModel::class.java]
        val reduceMotion = Settings.Global.getFloat(
            contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
        setSplashSystemUi(true)
        setContent {
            var showSplash by remember { mutableStateOf(true) }
            val state by viewModel.state.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val dark = when (state.prefs.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                else -> systemDark
            }
            LaunchedEffect(dark, showSplash) { setSplashSystemUi(showSplash, dark) }
            LoseWeightTheme(dark = dark, palette = state.prefs.themePalette) {
                if (showSplash) {
                    SplashScreen(
                        reduceMotion = reduceMotion,
                        onFinished = { showSplash = false },
                    )
                } else {
                    LoseWeightRoot(
                        vm = viewModel,
                        aiVm = aiViewModel,
                        onRequestStepPermission = {
                            if (app.container.stepSensorSource.isAvailable && !app.container.stepSensorSource.hasPermission()) {
                                requestStepPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                            }
                        },
                    )
                }
            }
        }
    }

    private fun setSplashSystemUi(splash: Boolean, dark: Boolean = systemDarkNow()) {
        val navColor = (if (dark) DarkLwColors else LightLwColors).bg
        window.statusBarColor = if (splash) Green900.toArgb() else AndroidColor.TRANSPARENT
        window.navigationBarColor = if (splash) Green900.toArgb() else navColor.toArgb()
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark && !splash
            isAppearanceLightNavigationBars = !dark && !splash
        }
    }

    private fun systemDarkNow(): Boolean =
        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
}
