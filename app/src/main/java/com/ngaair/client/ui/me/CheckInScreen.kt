package com.ngaair.client.ui.me

import com.ngaair.client.ui.common.NgaFilledGroup
import com.ngaair.client.ui.common.NgaGroupDivider
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.SessionSnapshot
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInScreen(
    onBack: () -> Unit,
) {
    val app = NgaAirApp.instance
    val settingsRepo = app.settingsRepository
    val session by app.sessionRepository.session
        .collectAsStateWithLifecycle(initialValue = app.sessionRepository.session.value)
    val autoOn by settingsRepo.autoCheckInOnLaunch
        .collectAsStateWithLifecycle(initialValue = settingsRepo.autoCheckInOnLaunch.value)
    val stamp by settingsRepo.lastCheckInStamp
        .collectAsStateWithLifecycle(initialValue = settingsRepo.lastCheckInStamp.value)
    val atMillis by settingsRepo.lastCheckInAtMillis
        .collectAsStateWithLifecycle(initialValue = settingsRepo.lastCheckInAtMillis.value)
    val missionClaimed by settingsRepo.lastCheckInMissionClaimed
        .collectAsStateWithLifecycle(initialValue = settingsRepo.lastCheckInMissionClaimed.value)

    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var signing by remember { mutableStateOf(false) }
    val extras = MaterialTheme.ngaExtra

    val todayStamp = remember(session.uid) {
        if (session.uid.isBlank()) "" else app.checkInStamp(session.uid)
    }
    val signedToday = session.isLoggedIn && todayStamp.isNotEmpty() && stamp == todayStamp
    val timeText = if (signedToday && atMillis > 0L) {
        formatCheckInTime(atMillis)
    } else {
        "—"
    }
    val missionText = when {
        !signedToday -> "—"
        missionClaimed -> "已领取"
        else -> "未领取"
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = { Text("签到") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.ngaExtra.groupedBackground,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
        ) {
            Text(
                text = "自动签到",
                style = MaterialTheme.typography.labelLarge,
                color = extras.secondaryLabel,
                modifier = Modifier.padding(
                    start = NgaDimens.screenCardInset + 4.dp,
                    end = NgaDimens.screenCardInset + 4.dp,
                    bottom = 6.dp,
                ),
            )
            Text(
                text = "登录后启动/回前台自动签；打开开关时立刻签一次（失败静默）。",
                style = MaterialTheme.typography.labelLarge,
                color = extras.tertiaryLabel,
                modifier = Modifier.padding(
                    start = NgaDimens.screenCardInset + 4.dp,
                    end = NgaDimens.screenCardInset + 4.dp,
                    bottom = 8.dp,
                ),
            )
            NgaFilledGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = NgaDimens.groupRowMinHeight)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "启动自动签到",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = autoOn,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                settingsRepo.setAutoCheckInOnLaunch(enabled)
                                if (enabled) {
                                    settingsRepo.clearCheckInRecord()
                                    val result = app.checkInNow()
                                    result.exceptionOrNull()?.message?.let {
                                        snackbar.showSnackbar(it)
                                    }
                                    result.getOrNull()?.message?.let {
                                        snackbar.showSnackbar(it)
                                    }
                                }
                            }
                        },
                    )
                }
            }

            Spacer(Modifier.height(NgaDimens.sectionGap))
            Text(
                text = "今日状态",
                style = MaterialTheme.typography.labelLarge,
                color = extras.secondaryLabel,
                modifier = Modifier.padding(
                    start = NgaDimens.screenCardInset + 4.dp,
                    end = NgaDimens.screenCardInset + 4.dp,
                    bottom = 8.dp,
                ),
            )
            NgaFilledGroup {
                StatusRow(label = "今日签到", value = if (signedToday) "已签到" else "未签到")
                NgaGroupDivider()
                StatusRow(label = "签到时间", value = timeText)
                NgaGroupDivider()
                StatusRow(label = "任务领取", value = missionText)
            }

            Spacer(Modifier.height(NgaDimens.sectionGap))
            NgaFilledGroup {
                Button(
                    onClick = {
                        if (signing || signedToday) return@Button
                        scope.launch {
                            signing = true
                            try {
                                val result = app.checkInNow()
                                val msg = result.getOrElse { e ->
                                    snackbar.showSnackbar(e.message ?: "签到失败")
                                    return@launch
                                }
                                snackbar.showSnackbar(msg.message)
                            } finally {
                                signing = false
                            }
                        }
                    },
                    enabled = !signing && session.isLoggedIn && !signedToday,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        when {
                            signing -> "签到中…"
                            signedToday -> "今日已签到"
                            else -> "立即签到"
                        },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
) {
    val extras = MaterialTheme.ngaExtra
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = NgaDimens.groupRowMinHeight)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = extras.secondaryLabel,
        )
    }
}

private val checkInTimeFmt: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm:ss")

private fun formatCheckInTime(millis: Long): String {
    val zoned = Instant.ofEpochMilli(millis).atZone(ZoneId.of("Asia/Shanghai"))
    return zoned.format(checkInTimeFmt)
}
