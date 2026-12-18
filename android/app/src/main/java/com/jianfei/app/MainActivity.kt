package com.jianfei.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import com.jianfei.app.ui.JianfeiRoot
import com.jianfei.app.ui.JianfeiViewModel
import com.jianfei.app.ui.SplashScreen
import com.jianfei.app.ui.theme.Green900
import com.jianfei.app.ui.theme.JianfeiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as JianfeiApp
        val vm = ViewModelProvider(this, JianfeiViewModel.Factory(app.container.repository))[JianfeiViewModel::class.java]
        val reduceMotion = Settings.Global.getFloat(
            contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
        setSplashSystemUi(true)
        setContent {
            var showSplash by remember { mutableStateOf(true) }
            JianfeiTheme {
                if (showSplash) {
                    SplashScreen(
                        reduceMotion = reduceMotion,
                        onFinished = {
                            showSplash = false
                            setSplashSystemUi(false)
                        },
                    )
                } else {
                    JianfeiRoot(vm)
                }
            }
        }
    }

    private fun setSplashSystemUi(splash: Boolean) {
        window.statusBarColor = if (splash) Green900.toArgb() else AndroidColor.TRANSPARENT
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !splash
    }
}
