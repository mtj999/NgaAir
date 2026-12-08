package com.ngaair.client.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.message.InteractionItem
import com.ngaair.client.ui.forum.ForumListScreen
import com.ngaair.client.ui.forum.ForumListViewModel
import com.ngaair.client.ui.me.MeScreen
import com.ngaair.client.ui.message.MessageScreen
import com.ngaair.client.ui.message.MessageViewModel
import com.ngaair.client.ui.theme.NgaBars
import com.ngaair.client.ui.theme.ngaExtra

@Composable
fun MainShell(
    messageVm: MessageViewModel,
    onForumClick: (Forum) -> Unit,
    onOpenSearch: () -> Unit,
    onEditForumFavorites: () -> Unit,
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
    onSystemMessageClick: () -> Unit,
    onPrivateMessageClick: () -> Unit,
    onComposeNewPrivateMessage: () -> Unit,
    onInteractionClick: (InteractionItem) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.COMMUNITY.name) }
    val current = MainTab.entries.firstOrNull { it.name == tab } ?: MainTab.COMMUNITY
    var meRefreshTick by rememberSaveable { mutableIntStateOf(0) }

    val messageState by messageVm.uiState.collectAsStateWithLifecycle()
    // 挂 MAIN 路由：进帖返回不重建；社区页本身可随路由释放
    val forumVm: ForumListViewModel = viewModel(factory = ForumListViewModel.factory())

    val barSurface = MaterialTheme.ngaExtra.barSurface

    Scaffold(
        // 顶栏 insets 交给各 Tab 自己的 TopAppBar，避免与子 Scaffold 双重垫高
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(barSurface)
                    .windowInsetsPadding(WindowInsets.navigationBars),
            ) {
                NavigationBar(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(NgaBars.BottomBarHeight),
                    containerColor = barSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    tonalElevation = 0.dp,
                ) {
                    MainTab.entries.forEach { item ->
                        val selected = item == current
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (selected) {
                                    when (item) {
                                        MainTab.COMMUNITY -> forumVm.refresh(force = true)
                                        MainTab.MESSAGE -> messageVm.refresh()
                                        MainTab.ME -> meRefreshTick += 1
                                    }
                                } else {
                                    tab = item.name
                                }
                            },
                            icon = {
                                if (item == MainTab.MESSAGE && messageState.hasAnyUnread) {
                                    BadgedBox(
                                        badge = {
                                            Badge(modifier = Modifier.size(8.dp))
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selected) {
                                                item.selectedIcon
                                            } else {
                                                item.unselectedIcon
                                            },
                                            contentDescription = item.label,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (selected) {
                                            item.selectedIcon
                                        } else {
                                            item.unselectedIcon
                                        },
                                        contentDescription = item.label,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                            ),
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val contentModifier = Modifier.padding(padding)
        // 社区常驻底层；切到消息/我的时盖住，不销毁，避免整页重装跳动
        Box(contentModifier.fillMaxSize()) {
            ForumListScreen(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f),
                onLoginClick = onLoginClick,
                onForumClick = onForumClick,
                onOpenSearch = onOpenSearch,
                onEditFavorites = onEditForumFavorites,
                viewModel = forumVm,
            )
            when (current) {
                MainTab.COMMUNITY -> Unit
                MainTab.MESSAGE -> Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    MessageScreen(
                        modifier = Modifier.fillMaxSize(),
                        onLoginClick = onLoginClick,
                        onSystemClick = onSystemMessageClick,
                        onPrivateClick = onPrivateMessageClick,
                        onComposeNew = onComposeNewPrivateMessage,
                        onInteractionClick = onInteractionClick,
                        viewModel = messageVm,
                    )
                }
                MainTab.ME -> Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    MeScreen(
                        modifier = Modifier.fillMaxSize(),
                        onLoginClick = onLoginClick,
                        onAddAccountClick = onAddAccountClick,
                        onMyProfileClick = onMyProfileClick,
                        onHistoryClick = onHistoryClick,
                        onFavoriteTopicsClick = onFavoriteTopicsClick,
                        onBlocklistClick = onBlocklistClick,
                        onCheckInClick = onCheckInClick,
                        onSettingsClick = onSettingsClick,
                        onPrivacyClick = onPrivacyClick,
                        onAboutClick = onAboutClick,
                        refreshTick = meRefreshTick,
                    )
                }
            }
        }
    }
}
