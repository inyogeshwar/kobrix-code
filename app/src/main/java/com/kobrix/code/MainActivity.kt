package com.kobrix.code

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kobrix.code.ui.KobrixMainScaffold
import com.kobrix.code.ui.KobrixViewModel
import com.kobrix.code.ui.theme.KobrixTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: KobrixViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsState()
            val dynamicColor by vm.dynamicColor.collectAsState()
            val accentPreset by vm.accentPreset.collectAsState()
            val fontScale by vm.fontScale.collectAsState()
            val isDark = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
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
