package com.ngaair.client.ui.message

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import android.os.SystemClock
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.message.InteractionItem
import com.ngaair.client.data.message.MessageApi
import com.ngaair.client.data.message.MessageInbox
import com.ngaair.client.data.network.NgaJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MessageUiState(
    val loggedIn: Boolean = false,
    val interactions: List<InteractionItem> = emptyList(),
    val systemPreview: String = "",
    val privatePreview: String = "",
    val privateUnread: Boolean = false,
    val systemUnread: Boolean = false,
    val interactionUnread: Boolean = false,
    val hasAnyUnread: Boolean = false,
    val refreshing: Boolean = false,
    val initialLoading: Boolean = true,
    val menuBusy: Boolean = false,
    val error: String? = null,
    val toast: String? = null,
)

class MessageViewModel(
    private val api: MessageApi = MessageApi(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(MessageUiState())
    val uiState: StateFlow<MessageUiState> = _uiState.asStateFlow()
    private var job: Job? = null
    /** 与收件箱刷新分离：冷启动/回前台只探红点。 */
    private var badgeJob: Job? = null
    private var lastBadgeAtMs: Long = 0L
    /** 消息页是否已成功拉过收件箱（避免切 Tab 反复自动打 get_all）。 */
    private var inboxReady = false

    init {
        viewModelScope.launch {
            NgaAirApp.instance.awaitSessionReady()
            var wasLoggedIn = false
            NgaAirApp.instance.sessionRepository.session.collect { session ->
                val loggedIn = session.isLoggedIn
                _uiState.update { it.copy(loggedIn = loggedIn) }
                if (loggedIn) {
                    // 登录边沿：先补本地未读 hint，再探红点（避免 if=0 盖掉种子）
                    if (!wasLoggedIn) {
                        seedLocalUnreadHintIfNeeded()
                        loadBadges(force = true)
                    }
                } else if (wasLoggedIn) {
                    job?.cancel()
                    job = null
                    badgeJob?.cancel()
                    badgeJob = null
                    lastBadgeAtMs = 0L
                    inboxReady = false
                    _uiState.update {
                        MessageUiState(loggedIn = false, initialLoading = false)
                    }
                }
                wasLoggedIn = loggedIn
            }
        }
    }

    /**
     * 底栏/铃铛红点：只打 noti `__act=if`，不清未读、不拉列表。
     * @param force 登录边沿忽略节流；回前台走节流避免刷接口。
     */
    fun loadBadges(force: Boolean = false) {
        if (!_uiState.value.loggedIn) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastBadgeAtMs < BADGE_MIN_INTERVAL_MS) return
        if (badgeJob?.isActive == true) return
        badgeJob = viewModelScope.launch {
            try {
                val uid = NgaAirApp.instance.sessionRepository.session.first().uid
                val status = api.fetchUnreadStatus()
                // get_all 后服务端 if 常为 0，本地逐条未读仍要亮红点
                val localInteraction = NgaAirApp.instance.interactionReadStore.unreadHint(uid)
                if (status.replyUnread > 0) {
                    NgaAirApp.instance.interactionReadStore.setUnreadHint(uid, true)
                }
                val interactionUnread = status.replyUnread > 0 || localInteraction
                val privateUnread = status.msgUnread > 0
                // 系统多为签到，不亮提醒；仍记下以便需要时排查
                val systemUnread = status.sysUnread > 0
                lastBadgeAtMs = SystemClock.elapsedRealtime()
                _uiState.update {
                    it.copy(
                        privateUnread = privateUnread,
                        systemUnread = systemUnread,
                        interactionUnread = interactionUnread,
                        hasAnyUnread = privateUnread || interactionUnread,
                        initialLoading = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 网络失败时仍尽量用本地互动未读提示
                val uid = runCatching {
                    NgaAirApp.instance.sessionRepository.session.first().uid
                }.getOrDefault("")
                val localInteraction = if (uid.isNotBlank()) {
                    runCatching {
                        NgaAirApp.instance.interactionReadStore.unreadHint(uid)
                    }.getOrDefault(false)
                } else {
                    false
                }
                _uiState.update {
                    it.copy(
                        interactionUnread = it.interactionUnread || localInteraction,
                        hasAnyUnread = it.privateUnread ||
                            it.interactionUnread || localInteraction,
                        initialLoading = false,
                    )
                }
            }
        }
    }

    /**
     * 升级/首次：本地还没有 hint 时静默 get_all 一次，把「逐条未读」写成 hint。
     * 须在同协程里先于 [loadBadges] 跑完，避免 if=0 覆盖。
     */
    private suspend fun seedLocalUnreadHintIfNeeded() {
        val uid = NgaAirApp.instance.sessionRepository.session.first().uid
        if (uid.isBlank()) return
        if (NgaAirApp.instance.interactionReadStore.hasHintKey(uid)) return
        if (job?.isActive == true) return
        val seedJob = viewModelScope.launch {
            try {
                applyInbox(api.fetchInbox(withNotiList = true), keepInteractions = false)
                inboxReady = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 种子失败不挡红点；下次进消息页再拉
            }
        }
        job = seedJob
        seedJob.join()
    }

    /** 首次进入消息页拉一次；之后只靠下拉 / 再点 Tab。 */
    fun loadInboxIfNeeded() {
        if (!_uiState.value.loggedIn || inboxReady) return
        refresh()
    }

    /** 手动刷新收件箱（下拉 / 再点消息 Tab / 重试）。 */
    fun refresh() {
        if (!_uiState.value.loggedIn) return
        job?.cancel()
        job = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    refreshing = true,
                    error = null,
                    initialLoading = !inboxReady && it.interactions.isEmpty(),
                )
            }
            try {
                applyInbox(api.fetchInbox(withNotiList = true), keepInteractions = false)
                inboxReady = true
            } catch (e: CancellationException) {
                _uiState.update { it.copy(refreshing = false, initialLoading = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        refreshing = false,
                        initialLoading = false,
                        error = NgaJson.shortParseError(e).replace("帖子", "消息"),
                    )
                }
            }
        }
    }

    fun markAllRead() {
        if (!_uiState.value.loggedIn || _uiState.value.menuBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(menuBusy = true, toast = null) }
            try {
                val uid = NgaAirApp.instance.sessionRepository.session.first().uid
                NgaAirApp.instance.interactionReadStore.markAllRead(uid, _uiState.value.interactions)
                api.markAllRead()
                applyInbox(api.fetchInbox(withNotiList = true), keepInteractions = false)
                inboxReady = true
                _uiState.update {
                    it.copy(
                        privateUnread = false,
                        systemUnread = false,
                        interactionUnread = false,
                        hasAnyUnread = false,
                        menuBusy = false,
                        toast = "未读消息已全部置为已读",
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(menuBusy = false, toast = e.message ?: "一键已读失败")
                }
            }
        }
    }

    /** 点进一条互动：仅消该条加粗。 */
    fun markInteractionRead(item: InteractionItem) {
        if (!_uiState.value.loggedIn || !item.unread) return
        viewModelScope.launch {
            val uid = NgaAirApp.instance.sessionRepository.session.first().uid
            val remaining = _uiState.value.interactions.count { it.unread && it.id != item.id }
            NgaAirApp.instance.interactionReadStore.markReadAndRefreshHint(
                uid,
                listOf(item.id),
                remainingUnread = remaining,
            )
            _uiState.update { state ->
                val next = state.interactions.map {
                    if (it.id == item.id) it.copy(unread = false) else it
                }
                val anyInteraction = next.any { it.unread }
                state.copy(
                    interactions = next,
                    interactionUnread = anyInteraction,
                    hasAnyUnread = state.privateUnread || anyInteraction,
                )
            }
        }
    }

    fun clearNotiList() {
        if (!_uiState.value.loggedIn || _uiState.value.menuBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(menuBusy = true, toast = null) }
            try {
                val uid = NgaAirApp.instance.sessionRepository.session.first().uid
                NgaAirApp.instance.interactionReadStore.markAllRead(uid, _uiState.value.interactions)
                api.clearNotiList()
                applyInbox(api.fetchInbox(withNotiList = true), keepInteractions = false)
                inboxReady = true
                _uiState.update {
                    it.copy(menuBusy = false, toast = "已清空提醒列表")
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(menuBusy = false, toast = e.message ?: "清空列表失败")
                }
            }
        }
    }

    fun consumeToast() {
        _uiState.update { it.copy(toast = null) }
    }

    private fun applyInbox(inbox: MessageInbox, keepInteractions: Boolean) {
        _uiState.update {
            it.copy(
                interactions = if (keepInteractions) it.interactions else inbox.interactions,
                systemPreview = inbox.systemPreview.ifBlank { it.systemPreview },
                privatePreview = inbox.privatePreview.ifBlank { it.privatePreview },
                privateUnread = inbox.privateUnread,
                systemUnread = inbox.systemUnread,
                interactionUnread = inbox.interactionUnread,
                hasAnyUnread = inbox.hasAnyUnread,
                refreshing = false,
                initialLoading = false,
                error = null,
            )
        }
    }

    companion object {
        /** 回前台探红点最短间隔，避免连切 Activity 打爆 if。 */
        private const val BADGE_MIN_INTERVAL_MS = 15_000L

        fun factory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MessageViewModel() as T
            }
        }
    }
}
