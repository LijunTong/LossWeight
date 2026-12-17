package com.jianfei.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import com.jianfei.app.ui.JianfeiRoot
import com.jianfei.app.ui.JianfeiViewModel
import com.jianfei.app.ui.theme.JianfeiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as JianfeiApp
        val vm = ViewModelProvider(this, JianfeiViewModel.Factory(app.container.repository))[JianfeiViewModel::class.java]
        setContent { JianfeiTheme { JianfeiRoot(vm) } }
    }
}
