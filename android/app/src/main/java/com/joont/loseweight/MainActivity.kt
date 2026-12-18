package com.joont.loseweight

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.Settings
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import com.joont.loseweight.ui.LoseWeightRoot
import com.joont.loseweight.ui.LoseWeightViewModel
import com.joont.loseweight.ui.SplashScreen
import com.joont.loseweight.ui.theme.Green900
import com.joont.loseweight.ui.theme.LoseWeightTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as LoseWeightApp
        val vm = ViewModelProvider(this, LoseWeightViewModel.Factory(app.container.repository, app.container.updateRepository, app.container.updateWorkController))[LoseWeightViewModel::class.java]
        val reduceMotion = Settings.Global.getFloat(
            contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
        setSplashSystemUi(true)
        setContent {
            var showSplash by remember { mutableStateOf(true) }
            LoseWeightTheme {
                if (showSplash) {
                    SplashScreen(
                        reduceMotion = reduceMotion,
                        onFinished = {
                            showSplash = false
                            setSplashSystemUi(false)
                        },
                    )
                } else {
                    LoseWeightRoot(vm)
                }
            }
        }
    }

    private fun setSplashSystemUi(splash: Boolean) {
        window.statusBarColor = if (splash) Green900.toArgb() else AndroidColor.TRANSPARENT
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !splash
    }
}
