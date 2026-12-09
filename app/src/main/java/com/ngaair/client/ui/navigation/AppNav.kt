package com.ngaair.client.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ngaair.client.data.editor.PostEditorPending
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.topic.TopicWarmup
import com.ngaair.client.ui.editor.PostEditorScreen
import com.ngaair.client.ui.forum.EditForumFavoritesScreen
import com.ngaair.client.ui.history.BrowseHistoryScreen
import com.ngaair.client.ui.login.LoginScreen
import com.ngaair.client.ui.me.AboutScreen
import com.ngaair.client.ui.me.BlocklistScreen
import com.ngaair.client.ui.me.CheckInScreen
import com.ngaair.client.ui.me.FavoriteTopicsScreen
import com.ngaair.client.ui.me.FollowListMode
import com.ngaair.client.ui.me.FollowListScreen
import com.ngaair.client.ui.message.MessageScreen
import com.ngaair.client.ui.message.MessageViewModel
import com.ngaair.client.ui.message.NewPrivateMessageScreen
import com.ngaair.client.ui.message.PrivateMessageDetailScreen
import com.ngaair.client.ui.message.PrivateMessageListScreen
import com.ngaair.client.ui.message.SystemMessageScreen
import com.ngaair.client.ui.settings.PrivacyScreen
import com.ngaair.client.ui.settings.SettingsScreen
import com.ngaair.client.ui.topic.ForumSearchScreen
import com.ngaair.client.ui.topic.ReplyChainScreen
import com.ngaair.client.ui.topic.TopicDetailScreen
import com.ngaair.client.ui.topic.TopicListScreen
import com.ngaair.client.ui.user.UserProfileScreen
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private const val KEY_POST_EDITOR_DONE = "post_editor_done"
private const val KEY_POST_EDITOR_TID = "post_editor_tid"

object Routes {
    const val MAIN = "main"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val LOGIN = "login"
    const val TOPIC_LIST = "topic_list"
    const val TOPIC_DETAIL = "topic_detail"
    const val POST_EDITOR = "post_editor"
    const val REPLY_CHAIN = "reply_chain"
    const val SYSTEM_MESSAGES = "system_messages"
    const val PRIVATE_MESSAGES = "private_messages"
    const val MESSAGE_DETAIL = "message_detail"
    const val NEW_PRIVATE_MESSAGE = "new_private_message"
    const val FORUM_SEARCH = "forum_search"
    const val BROWSE_HISTORY = "browse_history"
    const val FAVORITE_TOPICS = "favorite_topics"
    const val EDIT_FORUM_FAVORITES = "edit_forum_favorites"
    const val BLOCKLIST = "blocklist"
    const val FOLLOW_LIST = "follow_list"
    const val CHECK_IN = "check_in"
    const val PRIVACY = "privacy"
    const val NOTIFICATIONS = "notifications"
    const val USER_PROFILE = "user_profile"
}

@Composable
fun AppNav() {
    val navController = rememberNavController()
    // Activity 级共享：底栏与帖列表铃铛同一套未读
    val activity = LocalContext.current as ComponentActivity
    val messageVm: MessageViewModel = viewModel(
        viewModelStoreOwner = activity,
        factory = MessageViewModel.factory(),
    )
    val messageState by messageVm.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, messageVm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                messageVm.loadBadges()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 仅保留很短的进帖/返回过渡；其它交互尽量无动画
    val pageMs = 200
    val pageEase = FastOutSlowInEasing

    NavHost(
        navController = navController,
        startDestination = Routes.MAIN,
        enterTransition = {
            slideInHorizontally(tween(pageMs, easing = pageEase)) { it / 10 } +
                fadeIn(tween(pageMs, easing = pageEase))
        },
        exitTransition = {
            slideOutHorizontally(tween(pageMs, easing = pageEase)) { -it / 16 } +
                fadeOut(tween(160))
        },
        popEnterTransition = {
            fadeIn(tween(120))
        },
        popExitTransition = {
            slideOutHorizontally(tween(pageMs, easing = pageEase)) { it / 10 } +
                fadeOut(tween(180))
        },
    ) {
        composable(Routes.MAIN) {
            MainShell(
                messageVm = messageVm,
                onForumClick = { forum ->
                    openTopicList(navController, forum)
                },
                onOpenSearch = {
                    // 社区入口：全站帖子搜索（无 fid/stid）
                    navController.navigate("${Routes.FORUM_SEARCH}?name=${"搜索".urlEncode()}&fid=&stid=")
                },
                onEditForumFavorites = {
                    navController.navigate(Routes.EDIT_FORUM_FAVORITES)
                },
                onLoginClick = {
                    navController.navigate(Routes.LOGIN)
                },
                onAddAccountClick = {
                    navController.navigate(Routes.LOGIN)
                },
                onMyProfileClick = { uid, name ->
                    navController.navigate(userProfileRoute(uid, name))
                },
                onHistoryClick = {
                    navController.navigate(Routes.BROWSE_HISTORY)
                },
                onFavoriteTopicsClick = {
                    navController.navigate(Routes.FAVORITE_TOPICS)
                },
                onBlocklistClick = {
                    navController.navigate(Routes.BLOCKLIST)
                },
                onCheckInClick = {
                    navController.navigate(Routes.CHECK_IN)
                },
                onSettingsClick = {
                    navController.navigate(Routes.SETTINGS)
                },
                onPrivacyClick = {
                    navController.navigate(Routes.PRIVACY)
                },
                onAboutClick = {
                    navController.navigate(Routes.ABOUT)
                },
                onSystemMessageClick = {
                    navController.navigate(Routes.SYSTEM_MESSAGES)
                },
                onPrivateMessageClick = {
                    navController.navigate(Routes.PRIVATE_MESSAGES)
                },
                onComposeNewPrivateMessage = {
                    navController.navigate(newPrivateMessageRoute())
                },
                onInteractionClick = { item ->
                    messageVm.markInteractionRead(item)
                    openTopicDetail(
                        navController,
                        tid = item.tid,
                        title = item.subject,
                        pid = item.pid,
                        page = item.page,
                    )
                },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.PRIVACY) {
            PrivacyScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.CHECK_IN) {
            CheckInScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SYSTEM_MESSAGES) {
            SystemMessageScreen(
                onBack = { navController.popBackStack() },
                onOpen = { mid, title ->
                    navController.navigate(messageDetailRoute(mid, title, canReply = false))
                },
            )
        }
        composable(Routes.PRIVATE_MESSAGES) {
            PrivateMessageListScreen(
                onBack = { navController.popBackStack() },
                onOpen = { mid, title ->
                    navController.navigate(messageDetailRoute(mid, title, canReply = true))
                },
                onCompose = {
                    navController.navigate(newPrivateMessageRoute())
                },
            )
        }
        composable(
            route = "${Routes.NEW_PRIVATE_MESSAGE}?to={to}",
            arguments = listOf(
                navArgument("to") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            val to = entry.arguments?.getString("to").orEmpty().urlDecode()
            NewPrivateMessageScreen(
                initialTo = to,
                onBack = { navController.popBackStack() },
                onSent = {
                    navController.popBackStack()
                },
            )
        }
        composable(
            route = "${Routes.MESSAGE_DETAIL}?mid={mid}&title={title}&reply={reply}",
            arguments = listOf(
                navArgument("mid") { type = NavType.StringType },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("reply") {
                    type = NavType.BoolType
                    defaultValue = true
                },
            ),
        ) { entry ->
            val mid = entry.arguments?.getString("mid").orEmpty()
            val title = entry.arguments?.getString("title").orEmpty().urlDecode()
            val canReply = entry.arguments?.getBoolean("reply") ?: true
            PrivateMessageDetailScreen(
                mid = mid,
                title = title.ifBlank { "消息" },
                canReply = canReply,
                onBack = { navController.popBackStack() },
                onLeft = {
                    navController.popBackStack()
                },
            )
        }
        composable(Routes.LOGIN) {
            LoginScreen(
                onLoggedIn = {
                    navController.popBackStack()
                },
                onCancel = {
                    navController.popBackStack()
                },
            )
        }
        composable(Routes.NOTIFICATIONS) {
            MessageScreen(
                title = "互动提醒",
                onBack = { navController.popBackStack() },
                onLoginClick = { navController.navigate(Routes.LOGIN) },
                onSystemClick = { navController.navigate(Routes.SYSTEM_MESSAGES) },
                onPrivateClick = { navController.navigate(Routes.PRIVATE_MESSAGES) },
                onComposeNew = { navController.navigate(newPrivateMessageRoute()) },
                onInteractionClick = { item ->
                    messageVm.markInteractionRead(item)
                    openTopicDetail(
                        navController,
                        tid = item.tid,
                        title = item.subject,
                        pid = item.pid,
                        page = item.page,
                    )
                },
                viewModel = messageVm,
            )
        }
        composable(Routes.BROWSE_HISTORY) {
            BrowseHistoryScreen(
                onBack = { navController.popBackStack() },
                onOpenTopic = { tid, title ->
                    openTopicDetail(navController, tid = tid, title = title)
                },
            )
        }
        composable(Routes.EDIT_FORUM_FAVORITES) {
            EditForumFavoritesScreen(
                onBack = { navController.popBackStack() },
                onLoginClick = { navController.navigate(Routes.LOGIN) },
            )
        }
        composable(Routes.FAVORITE_TOPICS) {
            FavoriteTopicsScreen(
                onBack = { navController.popBackStack() },
                onOpenTopic = { tid, title ->
                    openTopicDetail(navController, tid = tid, title = title)
                },
            )
        }
        composable(Routes.BLOCKLIST) {
            BlocklistScreen(
                onBack = { navController.popBackStack() },
                onOpenUser = { uid, name ->
                    navController.navigate(userProfileRoute(uid, name))
                },
            )
        }
        composable(
            route = "${Routes.FOLLOW_LIST}?mode={mode}",
            arguments = listOf(
                navArgument("mode") {
                    type = NavType.StringType
                    defaultValue = FollowListMode.FOLLOWING.name
                },
            ),
        ) { entry ->
            val modeName = entry.arguments?.getString("mode").orEmpty()
            val mode = FollowListMode.entries.firstOrNull { it.name == modeName }
                ?: FollowListMode.FOLLOWING
            FollowListScreen(
                mode = mode,
                onBack = { navController.popBackStack() },
                onOpenUser = { uid, name ->
                    navController.navigate(userProfileRoute(uid, name))
                },
            )
        }
        composable(
            route = "${Routes.FORUM_SEARCH}?name={name}&fid={fid}&stid={stid}",
            arguments = listOf(
                navArgument("name") { type = NavType.StringType },
                navArgument("fid") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("stid") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            val name = entry.arguments?.getString("name").orEmpty().urlDecode()
            val fid = entry.arguments?.getString("fid").orEmpty().takeIf { it.isNotBlank() }
            val stid = entry.arguments?.getString("stid").orEmpty().takeIf { it.isNotBlank() }
            val forum = Forum(fid = fid, stid = stid, name = name.ifBlank { "版块" })
            ForumSearchScreen(
                forum = forum,
                onBack = { navController.popBackStack() },
                onTopicClick = { topic ->
                    val shortcut = topic.shortcutForum
                    if (shortcut != null) {
                        openTopicList(navController, shortcut)
                    } else {
                        openTopicDetail(
                            navController,
                            tid = topic.tid,
                            title = topic.title,
                            pid = topic.pid,
                        )
                    }
                },
                onForumClick = { hit ->
                    openTopicList(navController, hit)
                },
            )
        }
        composable(
            route = "${Routes.TOPIC_LIST}?name={name}&fid={fid}&stid={stid}",
            arguments = listOf(
                navArgument("name") { type = NavType.StringType },
                navArgument("fid") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("stid") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            val name = entry.arguments?.getString("name").orEmpty().urlDecode()
            val fid = entry.arguments?.getString("fid").orEmpty().takeIf { it.isNotBlank() }
            val stid = entry.arguments?.getString("stid").orEmpty().takeIf { it.isNotBlank() }
            val forum = Forum(fid = fid, stid = stid, name = name.ifBlank { "版块" })
            val editorDone by entry.savedStateHandle
                .getStateFlow(KEY_POST_EDITOR_DONE, false)
                .collectAsStateWithLifecycle()
            val editorTid = entry.savedStateHandle.get<String>(KEY_POST_EDITOR_TID)
            TopicListScreen(
                forum = forum,
                onBack = { navController.popBackStack() },
                onTopicClick = { topic ->
                    openTopicDetail(
                        navController,
                        tid = topic.tid,
                        title = topic.title,
                        pid = topic.pid,
                    )
                },
                onNeedLogin = {
                    navController.navigate(Routes.LOGIN)
                },
                onOpenSearch = {
                    navController.navigate(forum.toSearchRoute())
                },
                onOpenNotifications = {
                    navController.navigate(Routes.NOTIFICATIONS)
                },
                onOpenHistory = {
                    navController.navigate(Routes.BROWSE_HISTORY)
                },
                onOpenSubforum = { sub ->
                    openTopicList(navController, sub)
                },
                onOpenTopicById = { tid ->
                    openTopicDetail(
                        navController,
                        tid = tid,
                        title = "版头",
                        headerOnly = true,
                    )
                },
                onOpenEditor = { target ->
                    PostEditorPending.offer(target)
                    navController.navigate(Routes.POST_EDITOR)
                },
                postEditorSubmitted = editorDone,
                postEditorNewTid = editorTid,
                onPostEditorResultConsumed = {
                    entry.savedStateHandle[KEY_POST_EDITOR_DONE] = false
                    entry.savedStateHandle.remove<String>(KEY_POST_EDITOR_TID)
                },
                hasMessageUnread = messageState.hasAnyUnread,
            )
        }
        composable(
            route = "${Routes.TOPIC_DETAIL}?tid={tid}&title={title}&pid={pid}&page={page}&headerOnly={headerOnly}&pidOnly={pidOnly}",
            arguments = listOf(
                navArgument("tid") { type = NavType.StringType },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("pid") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("page") {
                    type = NavType.IntType
                    defaultValue = 1
                },
                navArgument("headerOnly") {
                    type = NavType.BoolType
                    defaultValue = false
                },
                navArgument("pidOnly") {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) { entry ->
            val tid = entry.arguments?.getString("tid").orEmpty()
            val title = entry.arguments?.getString("title").orEmpty().urlDecode()
            val pid = entry.arguments?.getString("pid").orEmpty()
            val page = entry.arguments?.getInt("page") ?: 1
            val headerOnly = entry.arguments?.getBoolean("headerOnly") ?: false
            val pidOnly = entry.arguments?.getBoolean("pidOnly") ?: false
            val editorDone by entry.savedStateHandle
                .getStateFlow(KEY_POST_EDITOR_DONE, false)
                .collectAsStateWithLifecycle()
            TopicDetailScreen(
                tid = tid,
                title = title.ifBlank { "帖子" },
                anchorPid = pid,
                anchorPage = page.coerceAtLeast(1),
                headerOnly = headerOnly,
                pidOnly = pidOnly,
                onBack = { navController.popBackStack() },
                onNeedLogin = {
                    navController.navigate(Routes.LOGIN)
                },
                onOpenTopic = { openTid, openTitle, openPid, openPage ->
                    openTopicDetail(
                        navController,
                        tid = openTid,
                        title = openTitle.ifBlank { "帖子" },
                        pid = openPid,
                        page = openPage.coerceAtLeast(1),
                    )
                },
                onOpenPidFloor = { openTid, openPid ->
                    openTopicDetail(
                        navController,
                        tid = openTid,
                        title = "单楼",
                        pid = openPid,
                        pidOnly = true,
                    )
                },
                onOpenUser = { openUid, openName ->
                    navController.navigate(userProfileRoute(openUid, openName))
                },
                onOpenPm = { to ->
                    navController.navigate(newPrivateMessageRoute(to))
                },
                onOpenReplyChain = { chainTid, chainPid, chainSourcePid, chainTitle ->
                    navController.navigate(
                        replyChainRoute(chainTid, chainPid, chainSourcePid, chainTitle),
                    )
                },
                onOpenEditor = { target ->
                    PostEditorPending.offer(target)
                    navController.navigate(Routes.POST_EDITOR)
                },
                postEditorSubmitted = editorDone,
                onPostEditorResultConsumed = {
                    entry.savedStateHandle[KEY_POST_EDITOR_DONE] = false
                    entry.savedStateHandle.remove<String>(KEY_POST_EDITOR_TID)
                },
            )
        }
        composable(Routes.POST_EDITOR) {
            val target = remember { PostEditorPending.take() }
            if (target == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
            } else {
                PostEditorScreen(
                    target = target,
                    onBack = { navController.popBackStack() },
                    onSubmitted = { newTid ->
                        navController.previousBackStackEntry?.savedStateHandle?.set(
                            KEY_POST_EDITOR_TID,
                            newTid.orEmpty(),
                        )
                        navController.previousBackStackEntry?.savedStateHandle?.set(
                            KEY_POST_EDITOR_DONE,
                            true,
                        )
                        navController.popBackStack()
                    },
                )
            }
        }
        composable(
            route = "${Routes.REPLY_CHAIN}?tid={tid}&pid={pid}&sourcePid={sourcePid}&title={title}",
            arguments = listOf(
                navArgument("tid") { type = NavType.StringType },
                navArgument("pid") { type = NavType.StringType },
                navArgument("sourcePid") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            val chainTid = entry.arguments?.getString("tid").orEmpty()
            val chainPid = entry.arguments?.getString("pid").orEmpty()
            val chainSourcePid = entry.arguments?.getString("sourcePid").orEmpty()
            val chainTitle = entry.arguments?.getString("title").orEmpty().urlDecode()
            ReplyChainScreen(
                tid = chainTid,
                pid = chainPid,
                sourcePid = chainSourcePid,
                title = chainTitle,
                onBack = { navController.popBackStack() },
                onOpenFloor = { openTid, openPid, openPage ->
                    openTopicDetail(
                        navController,
                        tid = openTid,
                        title = chainTitle.ifBlank { "帖子" },
                        pid = openPid,
                        page = openPage,
                    )
                },
                onOpenUser = { openUid, openName ->
                    navController.navigate(userProfileRoute(openUid, openName))
                },
            )
        }
        composable(
            route = "${Routes.USER_PROFILE}?uid={uid}&name={name}",
            arguments = listOf(
                navArgument("uid") { type = NavType.StringType },
                navArgument("name") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            val uid = entry.arguments?.getString("uid").orEmpty()
            val name = entry.arguments?.getString("name").orEmpty().urlDecode()
            UserProfileScreen(
                uid = uid,
                hintName = name,
                onBack = { navController.popBackStack() },
                onNeedLogin = { navController.navigate(Routes.LOGIN) },
                onTopicClick = { topic ->
                    openTopicDetail(
                        navController,
                        tid = topic.tid,
                        title = topic.title,
                        pid = topic.pid,
                    )
                },
                onOpenPm = { to ->
                    navController.navigate(newPrivateMessageRoute(to))
                },
                onOpenFollowing = {
                    navController.navigate(followListRoute(FollowListMode.FOLLOWING))
                },
                onOpenFans = {
                    navController.navigate(followListRoute(FollowListMode.FANS))
                },
            )
        }
    }
}

private fun openTopicList(nav: NavHostController, forum: Forum) {
    nav.navigate(forum.toTopicListRoute())
    TopicWarmup.prefetchList(fid = forum.fid, stid = forum.stid)
}

private fun openTopicDetail(
    nav: NavHostController,
    tid: String,
    title: String,
    pid: String = "",
    page: Int = 1,
    headerOnly: Boolean = false,
    pidOnly: Boolean = false,
) {
    nav.navigate(
        topicDetailRoute(
            tid = tid,
            title = title,
            pid = pid,
            page = page,
            headerOnly = headerOnly,
            pidOnly = pidOnly,
        ),
    )
    if (pidOnly) {
        // 单楼页不预热整帖
        return
    }
    // 预热整页；pid 只进路由供进页滚楼，不参与请求
    TopicWarmup.prefetchDetail(
        tid = tid,
        page = if (headerOnly) 1 else page.coerceAtLeast(1),
        pid = null,
        onlyLouZero = headerOnly,
    )
}

private fun Forum.toTopicListRoute(): String {
    val n = name.urlEncode()
    val f = fid.orEmpty().urlEncode()
    val s = stid.orEmpty().urlEncode()
    return "${Routes.TOPIC_LIST}?name=$n&fid=$f&stid=$s"
}

private fun Forum.toSearchRoute(): String {
    val n = name.urlEncode()
    val f = fid.orEmpty().urlEncode()
    val s = stid.orEmpty().urlEncode()
    return "${Routes.FORUM_SEARCH}?name=$n&fid=$f&stid=$s"
}

private fun com.ngaair.client.data.topic.TopicSummary.toDetailRoute(): String {
    return topicDetailRoute(tid = tid, title = title, pid = pid)
}

private fun topicDetailRoute(
    tid: String,
    title: String,
    pid: String = "",
    page: Int = 1,
    headerOnly: Boolean = false,
    pidOnly: Boolean = false,
): String {
    return "${Routes.TOPIC_DETAIL}?tid=${tid.urlEncode()}" +
        "&title=${title.urlEncode()}" +
        "&pid=${pid.urlEncode()}" +
        "&page=${page.coerceAtLeast(1)}" +
        "&headerOnly=$headerOnly" +
        "&pidOnly=$pidOnly"
}

private fun userProfileRoute(uid: String, name: String = ""): String {
    return "${Routes.USER_PROFILE}?uid=${uid.urlEncode()}&name=${name.urlEncode()}"
}

private fun newPrivateMessageRoute(to: String = ""): String {
    return "${Routes.NEW_PRIVATE_MESSAGE}?to=${to.urlEncode()}"
}

private fun followListRoute(mode: FollowListMode): String {
    return "${Routes.FOLLOW_LIST}?mode=${mode.name.urlEncode()}"
}

private fun replyChainRoute(
    tid: String,
    pid: String,
    sourcePid: String,
    title: String,
): String {
    return "${Routes.REPLY_CHAIN}?tid=${tid.urlEncode()}" +
        "&pid=${pid.urlEncode()}" +
        "&sourcePid=${sourcePid.urlEncode()}" +
        "&title=${title.urlEncode()}"
}

private fun messageDetailRoute(mid: String, title: String, canReply: Boolean): String {
    return "${Routes.MESSAGE_DETAIL}?mid=${mid.urlEncode()}&title=${title.urlEncode()}&reply=$canReply"
}

private fun String.urlEncode(): String =
    URLEncoder.encode(this, StandardCharsets.UTF_8.name())

private fun String.urlDecode(): String =
    URLDecoder.decode(this, StandardCharsets.UTF_8.name())




