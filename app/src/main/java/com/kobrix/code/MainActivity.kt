package com.kobrix.code

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kobrix.code.core.storage.ProviderCatalogRepository
import com.kobrix.code.engine.core.KobrixAnalytics
import com.kobrix.code.engine.core.KobrixI18n
import com.kobrix.code.ui.KobrixMainScaffold
import com.kobrix.code.ui.KobrixViewModel
import com.kobrix.code.ui.theme.KobrixTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = ProviderCatalogRepository(applicationContext)
        KobrixI18n.loadCached(applicationContext, repo.getAppLanguage())
        setContent {
            val vm: KobrixViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsState()
            val dynamicColor by vm.dynamicColor.collectAsState()
            val accentPreset by vm.accentPreset.collectAsState()
            val fontScale by vm.fontScale.collectAsState()
            val isRtl by KobrixI18n.isRtl.collectAsState()
            LaunchedEffect(Unit) {
                KobrixAnalytics.sendDailyHeartbeatIfOptedIn(repo)
            }
            val isDark = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            val layoutDir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                KobrixTheme(
                    darkTheme = isDark,
                    dynamicColor = dynamicColor,
                    accentPreset = accentPreset,
                    fontScale = fontScale
                ) {
                    KobrixMainScaffold(vm = vm)
                }
            }
        }
    }
}
