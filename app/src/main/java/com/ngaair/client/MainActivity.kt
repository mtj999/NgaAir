package com.ngaair.client

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ngaair.client.ui.navigation.AppNav
import com.ngaair.client.ui.theme.NgaTheme
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // 本地盘（会话/设置/版块）在 IO 灌好后再进主导航，避免主线程 runBlocking
            var diskReady by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                withTimeoutOrNull(2_000L) { NgaAirApp.instance.awaitForumDiskReady() }
                diskReady = true
            }
            if (!diskReady) {
                Box(Modifier.fillMaxSize())
                return@setContent
            }
            val settings = NgaAirApp.instance.settingsRepository
            val themeMode by settings.themeMode
                .collectAsStateWithLifecycle(initialValue = settings.themeMode.value)
            NgaTheme(themeMode = themeMode) {
                AppNav()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // 启动 / 从后台回到前台时尝试自动签到（设置关或未登录则内部直接返回）
        NgaAirApp.instance.scheduleAutoCheckIn()
    }
}
