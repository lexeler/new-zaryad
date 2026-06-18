package com.lexeler.zaryad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lexeler.zaryad.data.prefs.Settings
import com.lexeler.zaryad.ui.ZaryadRoot
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.screens.OnboardingScreen
import com.lexeler.zaryad.ui.theme.ZaryadTheme
import com.lexeler.zaryad.ui.theme.accentForKey

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by Graph.settings.settings.collectAsStateWithLifecycle(initialValue = Settings())
            ZaryadTheme(accent = accentForKey(settings.accentKey)) {
                val vm: ZaryadViewModel = viewModel()
                val habits by vm.habits.collectAsStateWithLifecycle()
                // Онбординг показываем только свежей установке (нет привычек и флаг не стоит).
                if (!settings.onboardingComplete && habits.isEmpty()) {
                    OnboardingScreen(vm, modifier = Modifier.fillMaxSize())
                } else {
                    ZaryadRoot(vm)
                }
            }
        }
    }
}
