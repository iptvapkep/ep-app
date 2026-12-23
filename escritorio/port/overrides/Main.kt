package com.nuevaiptv.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nuevaiptv.app.ui.*

fun main() = application {
    val state = rememberWindowState(width = 1280.dp, height = 800.dp)
    Window(onCloseRequest = ::exitApplication, title = "EP", state = state, onPreviewKeyEvent = { BackBus.onKey(it) }) {
        val vm: AppViewModel = viewModel { AppViewModel() }
        LaunchedEffect(Unit) { vm.isTv = false; vm.syncRemoteHost() }
        val s = vm.settings
        val d = LocalDensity.current
        val cfg = LocalConfiguration.current
        val phone = false
        val narrow = cfg.screenWidthDp < 720
        CompositionLocalProvider(LocalEn provides (s.lang == "en"), LocalPhone provides phone, LocalNarrow provides narrow,
            LocalDensity provides Density(d.density, (d.fontScale * s.fontScale).coerceAtMost(1.15f))) {
            NovaTheme {
                Box(Modifier.fillMaxSize().padding(s.safeMargin.dp)) {
                    when (vm.stage) {
                        Stage.LOGIN -> LoginScreen(vm)
                        Stage.PROFILES -> ProfilesScreen(vm)
                        Stage.MAIN -> MainShell(vm)
                    }
                }
            }
        }
    }
}
