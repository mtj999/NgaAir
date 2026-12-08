package com.ngaair.client.ui.me

import com.ngaair.client.ui.common.NgaFilledGroup
import com.ngaair.client.ui.common.NgaGroupDivider
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeScreen(
    onLoginClick: () -> Unit,
    onAddAccountClick: () -> Unit = onLoginClick,
    onMyProfileClick: (uid: String, name: String) -> Unit,
    onHistoryClick: () -> Unit,
    onFavoriteTopicsClick: () -> Unit,
    onBlocklistClick: () -> Unit,
    onCheckInClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    onAboutClick: () -> Unit,
    modifier: Modifier = Modifier,
    refreshTick: Int = 0,
) {
    val sessionRepo = NgaAirApp.instance.sessionRepository
    val session by sessionRepo.session.collectAsStateWithLifecycle(
        initialValue = sessionRepo.session.value,
    )
    val accounts by sessionRepo.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    var refreshJob by remember { mutableStateOf<Job?>(null) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    val extras = MaterialTheme.ngaExtra

    val otherAccounts = remember(accounts, session.uid) {
        accounts.filter { it.isLoggedIn && it.uid != session.uid }
    }

    fun refreshProfile() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            val snap = sessionRepo.session.first()
            if (!snap.isLoggedIn) return@launch
            refreshing = true
            try {
                sessionRepo.refreshProfileName()
            } finally {
                refreshing = false
            }
        }
    }

    fun requireLoginThen(action: () -> Unit) {
        if (session.isLoggedIn) action() else onLoginClick()
    }

    LaunchedEffect(refreshTick) {
        if (refreshTick <= 0) return@LaunchedEffect
        refreshProfile()
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("退出登录") },
            text = { Text("确定退出当前账号？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        scope.launch { sessionRepo.logout() }
                    },
                ) {
                    Text("退出")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("取消")
                }
            },
        )
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        modifier = modifier,
        topBar = {
            NgaTopAppBar(
                title = { Text("我的") },
            )
        },
        containerColor = MaterialTheme.ngaExtra.groupedBackground,
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { refreshProfile() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
            ) {
                NgaFilledGroup {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (session.isLoggedIn) Modifier
                                else Modifier.clickable(onClick = onLoginClick),
                            )
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    ) {
                        if (session.isLoggedIn) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = session.userName.ifBlank { "用户 ${session.uid}" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { showLogoutConfirm = true }) {
                                    Text("退出")
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "未登录",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "点击登录账号",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "去登录",
                                    tint = extras.tertiaryLabel,
                                )
                            }
                        }
                    }
                }

                if (session.isLoggedIn) {
                    Text(
                        text = "账号",
                        style = MaterialTheme.typography.labelLarge,
                        color = extras.tertiaryLabel,
                        modifier = Modifier.padding(
                            horizontal = NgaDimens.screenCardInset + 4.dp,
                            vertical = 12.dp,
                        ),
                    )
                    NgaFilledGroup {
                        otherAccounts.forEachIndexed { index, account ->
                            if (index > 0) NgaGroupDivider()
                            MeEntry(
                                title = account.userName.ifBlank { "UID ${account.uid}" },
                                subtitle = "UID ${account.uid}",
                                onClick = {
                                    scope.launch { sessionRepo.switchAccount(account.uid) }
                                },
                            )
                        }
                        if (otherAccounts.isNotEmpty()) NgaGroupDivider()
                        MeEntry(title = "添加账号", onClick = onAddAccountClick)
                    }
                }

                Text(
                    text = "功能",
                    style = MaterialTheme.typography.labelLarge,
                    color = extras.tertiaryLabel,
                    modifier = Modifier.padding(
                        horizontal = NgaDimens.screenCardInset + 4.dp,
                        vertical = 12.dp,
                    ),
                )
                NgaFilledGroup {
                    MeEntry(
                        title = "我的主页",
                        onClick = {
                            requireLoginThen {
                                onMyProfileClick(session.uid, session.userName)
                            }
                        },
                    )
                    NgaGroupDivider()
                    MeEntry(title = "浏览历史", onClick = onHistoryClick)
                    NgaGroupDivider()
                    MeEntry(
                        title = "收藏的主题",
                        onClick = { requireLoginThen(onFavoriteTopicsClick) },
                    )
                    NgaGroupDivider()
                    MeEntry(
                        title = "黑名单",
                        onClick = { requireLoginThen(onBlocklistClick) },
                    )
                    NgaGroupDivider()
                    MeEntry(
                        title = "签到",
                        onClick = { requireLoginThen(onCheckInClick) },
                    )
                }

                Spacer(Modifier.height(12.dp))
                NgaFilledGroup {
                    MeEntry(title = "设置", onClick = onSettingsClick)
                    NgaGroupDivider()
                    MeEntry(title = "隐私", onClick = onPrivacyClick)
                    NgaGroupDivider()
                    MeEntry(title = "关于", onClick = onAboutClick)
                }
            }
        }
    }
}

@Composable
private fun MeEntry(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    val extras = MaterialTheme.ngaExtra
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = NgaDimens.groupRowMinHeight)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.secondaryLabel,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = extras.tertiaryLabel,
        )
    }
}
