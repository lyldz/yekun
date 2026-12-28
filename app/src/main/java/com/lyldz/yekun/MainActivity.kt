package com.lyldz.yekun

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lyldz.yekun.ui.YekunApp
import com.lyldz.yekun.ui.YekunViewModel
import com.lyldz.yekun.data.SettingsDataStore
import com.lyldz.yekun.domain.AppThemeMode

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        val windowTheme = SettingsDataStore.resolveWindowThemeMode(this)
        setTheme(
            if (windowTheme == AppThemeMode.BUCKWHEAT_LIGHT) {
                R.style.Theme_Yekun_Light
            } else {
                R.style.Theme_Yekun
            }
        )
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        val app = application as YekunApplication
        val factory = YekunViewModel.Factory(
            app.repository,
            app.backupRepository,
            app.updateRepository,
            app.exchangeRateRepository,
            app::clearLocalArtifacts
        )
        setContent {
            val viewModel: YekunViewModel = viewModel(factory = factory)
            YekunApp(viewModel = viewModel)
        }
    }
}
