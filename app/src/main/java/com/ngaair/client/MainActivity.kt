package com.ngaair.client

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ngaair.client.ui.navigation.AppNav
import com.ngaair.client.ui.theme.NgaTheme
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 首帧前等本地目录+收藏灌完（仅读盘，不联网），避免社区首页空→满跳变
        runBlocking {
            withTimeoutOrNull(2_000L) { NgaAirApp.instance.awaitForumDiskReady() }
        }
        setContent {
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
