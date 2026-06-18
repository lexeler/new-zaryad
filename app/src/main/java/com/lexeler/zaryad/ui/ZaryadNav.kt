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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!showSettings && !showHabits) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = i == tabIndex,
                            onClick = { tabIndex = i },
                            icon = { Icon(painterResource(t.iconRes), contentDescription = t.label) },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.background,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { inner ->
        val content = Modifier.fillMaxSize().padding(inner)
        when {
            showSettings -> SettingsScreen(vm, onBack = { showSettings = false }, modifier = content)
            showHabits -> HabitsScreen(vm, onBack = { showHabits = false }, modifier = content)
            else -> AnimatedContent(
                targetState = tabIndex,
                transitionSpec = {
                    // Лёгкий направленный слайд (1/4 ширины) + затухание — глубина без мельтешения.
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(
                        initialOffsetX = { it * dir / 4 },
                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                    ) + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(
                            targetOffsetX = { -it * dir / 4 },
                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(150)))
                },
                label = "tabContent",
            ) { index ->
                when (tabs[index]) {
                    Tab.TODAY -> TodayScreen(
                        vm,
                        onOpenSettings = { showSettings = true },
                        onOpenStudy = { tabIndex = Tab.STUDY.ordinal },
                        onOpenHabits = { showHabits = true },
                        modifier = content,
                    )
                    Tab.STUDY -> StudyScreen(vm, modifier = content)
                    Tab.CALENDAR -> CalendarScreen(vm, modifier = content)
                    Tab.STATS -> StatsScreen(vm, modifier = content)
                }
            }
        }
    }
}
