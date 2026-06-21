package com.lexeler.zaryad.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lexeler.zaryad.ui.components.GlassNavBar
import com.lexeler.zaryad.ui.components.NavItem
import com.lexeler.zaryad.ui.theme.screenBackground
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.lexeler.zaryad.R
import com.lexeler.zaryad.ui.screens.CalendarScreen
import com.lexeler.zaryad.ui.screens.HabitsScreen
import com.lexeler.zaryad.ui.screens.SettingsScreen
import com.lexeler.zaryad.ui.screens.StatsScreen
import com.lexeler.zaryad.ui.screens.StudyScreen
import com.lexeler.zaryad.ui.screens.TodayScreen

private enum class Tab(val label: String, val iconRes: Int) {
    TODAY("Сегодня", R.drawable.ic_today),
    STUDY("Учёба", R.drawable.ic_study),
    CALENDAR("Календарь", R.drawable.ic_calendar),
    STATS("Статистика", R.drawable.ic_stats),
}

@Composable
fun ZaryadRoot(vm: ZaryadViewModel) {
    val context = LocalContext.current

    LifecycleResumeEffect(Unit) {
        vm.refreshToday()
        onPauseOrDispose { }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}
    var askedNotif by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!askedNotif) {
            askedNotif = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showHabits by rememberSaveable { mutableStateOf(false) }
    val tabs = remember { Tab.entries.toList() }
    val tab = tabs[tabIndex]

    if (showSettings) BackHandler { showSettings = false }
    if (showHabits) BackHandler { showHabits = false }

    val onMainTab = !showSettings && !showHabits
    val hazeState = remember { HazeState() }
    val navItems = remember { Tab.entries.map { NavItem(it.label, it.iconRes) } }

    Box(Modifier.fillMaxSize()) {
        // Фон + контент — источник размытия для плавающей стеклянной навигации.
        Box(
            Modifier.fillMaxSize()
                .screenBackground(MaterialTheme.colorScheme.primary)
                .hazeSource(hazeState),
        ) {
            when {
                showSettings -> SettingsScreen(
                    vm, onBack = { showSettings = false },
                    modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                )
                showHabits -> HabitsScreen(
                    vm, onBack = { showHabits = false },
                    modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                )
                else -> AnimatedContent(
                    targetState = tabIndex,
                    transitionSpec = {
                        // Спокойное перекрёстное затухание — плавно, без слайда и мельтешения.
                        fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(180, easing = FastOutSlowInEasing))
                    },
                    label = "tabContent",
                ) { index ->
                    val m = Modifier.fillMaxSize().statusBarsPadding()
                    when (tabs[index]) {
                        Tab.TODAY -> TodayScreen(
                            vm,
                            onOpenSettings = { showSettings = true },
                            onOpenStudy = { tabIndex = Tab.STUDY.ordinal },
                            onOpenHabits = { showHabits = true },
                            modifier = m,
                        )
                        Tab.STUDY -> StudyScreen(vm, modifier = m)
                        Tab.CALENDAR -> CalendarScreen(vm, modifier = m)
                        Tab.STATS -> StatsScreen(vm, modifier = m)
                    }
                }
            }
        }

        // Плавающая навигация «жидкое стекло» — поверх контента, который сквозь неё размывается.
        if (onMainTab) {
            GlassNavBar(
                items = navItems,
                selected = tabIndex,
                onSelect = { tabIndex = it },
                hazeState = hazeState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
    }
}
