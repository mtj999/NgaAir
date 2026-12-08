package com.ngaair.client.ui.topic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.forum.ForumFavorApi
import com.ngaair.client.data.topic.ForumHeader
import com.ngaair.client.data.topic.SubforumFilterApi
import com.ngaair.client.data.topic.SubforumItem
import com.ngaair.client.data.topic.TopicListApi
import com.ngaair.client.data.topic.TopicListMode
import com.ngaair.client.data.topic.TopicPreviewApi
import com.ngaair.client.data.topic.TopicReplyOrder
import com.ngaair.client.data.topic.TopicSummary
import com.ngaair.client.data.topic.TopicWarmup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TopicListUiState(
    val forum: Forum,
    val topics: List<TopicSummary> = emptyList(),
    val subforums: List<SubforumItem> = emptyList(),
    val forumInfo: String = "",
    val forumHeader: ForumHeader? = null,
    val mode: TopicListMode = TopicListMode.NEW_REPLY,
    val replyOrder: TopicReplyOrder = TopicReplyOrder.LAST_REPLY,
    val page: Int = 1,
    val totalPages: Int = 1,
    val refreshing: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val initialLoading: Boolean = true,
    val showListImages: Boolean = false,
    val showForumShortcuts: Boolean = false,
    val forumFavored: Boolean = false,
    /** 翻页后需要滚到顶。 */
    val scrollToTopToken: Long = 0L,
)

class TopicListViewModel(
    forum: Forum,
    private val api: TopicListApi = TopicListApi(),
    private val previewApi: TopicPreviewApi = TopicPreviewApi(),
    private val favorApi: ForumFavorApi = ForumFavorApi(),
    private val subforumFilterApi: SubforumFilterApi = SubforumFilterApi(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(TopicListUiState(forum = forum))
    val uiState: StateFlow<TopicListUiState> = _uiState.asStateFlow()

    private val previewCache = object : LinkedHashMap<String, List<String>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>?): Boolean {
            return size > PREVIEW_CACHE_MAX
        }
    }
    private val previewJobs = mutableMapOf<String, Job>()
    private var lastVisibleTids: List<String> = emptyList()
    private var loadJob: Job? = null
    private var loadGeneration: Long = 0L
    /** 本页接口原文；关「显示版块镜像」时再过滤，避免开关切回时丢数据。 */
    private var rawTopics: List<TopicSummary> = emptyList()

    init {
        refreshFavorStatus()
        loadPage(1, scrollTop = false)
    }

    fun setShowListImages(enabled: Boolean) {
        if (_uiState.value.showListImages == enabled) return
        _uiState.update { it.copy(showListImages = enabled) }
        if (!enabled) {
            cancelAllPreviewJobs()
            rawTopics = rawTopics.map { it.copy(previewUrls = emptyList()) }
            _uiState.update { state ->
                state.copy(topics = filterTopics(rawTopics, state.showForumShortcuts))
            }
        } else {
            schedulePreviews()
        }
    }

    fun setShowForumShortcuts(enabled: Boolean) {
        if (_uiState.value.showForumShortcuts == enabled) return
        _uiState.update {
            it.copy(
                showForumShortcuts = enabled,
                topics = filterTopics(rawTopics, enabled),
            )
        }
        schedulePreviews()
    }

    fun onVisibleTopics(tids: List<String>) {
        lastVisibleTids = tids
        schedulePreviews()
    }

    fun refresh() {
        TopicWarmup.cancelList()
        loadPage(_uiState.value.page.coerceAtLeast(1), scrollTop = false, forceRefresh = true)
        refreshFavorStatus()
    }

    fun loadPage(page: Int, scrollTop: Boolean = true, forceRefresh: Boolean = false) {
        val state = _uiState.value
        cancelAllPreviewJobs()
        loadJob?.cancel()
        val generation = ++loadGeneration
        val mode = state.mode
        val replyOrder = state.replyOrder
        val forum = state.forum
        loadJob = viewModelScope.launch {
            val empty = _uiState.value.topics.isEmpty()
            _uiState.update {
                it.copy(
                    loading = !forceRefresh || empty,
                    refreshing = forceRefresh && !empty,
                    error = null,
                    initialLoading = empty,
                )
            }
            try {
                val pageNum = page.coerceAtLeast(1)
                val warmed = if (!forceRefresh) {
                    TopicWarmup.takeList(
                        fid = forum.fid,
                        stid = forum.stid,
                        page = pageNum,
                        mode = mode,
                        replyOrder = replyOrder,
                    )
                } else {
                    null
                }
                val result = warmed ?: api.fetchPage(
                    fid = forum.fid,
                    stid = forum.stid,
                    page = pageNum,
                    mode = mode,
                    replyOrder = replyOrder,
                )
                if (generation != loadGeneration) return@launch
                rawTopics = result.topics.map { mergeCachedPreview(it) }
                val showShortcuts = _uiState.value.showForumShortcuts
                _uiState.update {
                    it.copy(
                        topics = filterTopics(rawTopics, showShortcuts),
                        subforums = result.subforums.ifEmpty { it.subforums },
                        forumInfo = result.forumInfo.ifBlank { it.forumInfo },
                        forumHeader = result.forumHeader ?: it.forumHeader,
                        page = result.page.coerceAtLeast(1),
                        totalPages = result.totalPages,
                        loading = false,
                        refreshing = false,
                        initialLoading = false,
                        error = null,
                        scrollToTopToken = if (scrollTop) it.scrollToTopToken + 1 else it.scrollToTopToken,
                        forum = if (result.forumName.isNotBlank() && it.forum.name.isBlank()) {
                            it.forum.copy(name = result.forumName)
                        } else {
                            it.forum
                        },
                    )
                }
                schedulePreviews()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation != loadGeneration) return@launch
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        initialLoading = false,
                        error = friendlyTopicListError(e.message),
                    )
                }
            }
        }
    }

    fun clearError() {
        if (_uiState.value.error == null) return
        _uiState.update { it.copy(error = null) }
    }

    fun setMode(mode: TopicListMode) {
        if (_uiState.value.mode == mode) return
        cancelAllPreviewJobs()
        previewCache.clear()
        lastVisibleTids = emptyList()
        rawTopics = emptyList()
        _uiState.update {
            it.copy(
                mode = mode,
                topics = emptyList(),
                page = 1,
                totalPages = 1,
                loading = false,
                refreshing = false,
                error = null,
            )
        }
        loadPage(1, forceRefresh = true)
    }

    fun toggleReplyOrder() {
        if (_uiState.value.mode != TopicListMode.NEW_REPLY) return
        val next = when (_uiState.value.replyOrder) {
            TopicReplyOrder.LAST_REPLY -> TopicReplyOrder.POST_DATE
            TopicReplyOrder.POST_DATE -> TopicReplyOrder.LAST_REPLY
        }
        cancelAllPreviewJobs()
        previewCache.clear()
        rawTopics = emptyList()
        _uiState.update {
            it.copy(
                replyOrder = next,
                topics = emptyList(),
                page = 1,
                totalPages = 1,
                loading = false,
                refreshing = false,
                error = null,
            )
        }
        loadPage(1, forceRefresh = true)
    }

    /**
     * 拨子版显示开关。开 = 父版列表显示该子版帖。
     * 成功后刷新本页；失败回滚并回调错误文案。
     */
    fun setSubforumShown(
        item: SubforumItem,
        shown: Boolean,
        onError: (String) -> Unit,
    ) {
        val parentFid = _uiState.value.forum.fid?.takeIf { it.isNotBlank() }
        if (parentFid == null) {
            onError("合集列表不支持子版块显示设置")
            return
        }
        if (!item.filterable || item.filterId.isBlank()) {
            onError("该条目不支持显示设置")
            return
        }
        viewModelScope.launch {
            val session = NgaAirApp.instance.sessionRepository.session.first()
            if (!session.isLoggedIn) {
                onError("登录后才能修改子版块显示设置")
                return@launch
            }
            val prev = _uiState.value.subforums
            _uiState.update { state ->
                state.copy(
                    subforums = state.subforums.map {
                        if (it.key == item.key) it.copy(selected = shown) else it
                    },
                )
            }
            try {
                subforumFilterApi.setShown(
                    parentFid = parentFid,
                    filterId = item.filterId,
                    shown = shown,
                )
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(subforums = prev) }
                onError(e.message ?: "子版块状态同步失败，请重试")
            }
        }
    }

    fun toggleForumFavorite(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val forum = _uiState.value.forum
            val favored = _uiState.value.forumFavored
            try {
                if (favored) favorApi.remove(forum) else favorApi.add(forum)
                val now = !favored
                _uiState.update { it.copy(forumFavored = now) }
                runCatching {
                    val uid = NgaAirApp.instance.sessionRepository.session.first().uid
                    NgaAirApp.instance.forumRepository.refreshFavorites(uid)
                }
                onResult(now, if (now) "已收藏版块" else "已取消收藏")
            } catch (e: Exception) {
                onResult(favored, e.message ?: "收藏失败")
            }
        }
    }

    private fun refreshFavorStatus() {
        viewModelScope.launch {
            runCatching {
                NgaAirApp.instance.awaitSessionReady()
                val session = NgaAirApp.instance.sessionRepository.session.first()
                if (!session.isLoggedIn) {
                    _uiState.update { it.copy(forumFavored = false) }
                    return@launch
                }
                val list = favorApi.listFavorites()
                val key = _uiState.value.forum.key
                _uiState.update { it.copy(forumFavored = list.any { f -> f.key == key }) }
            }
        }
    }

    private fun schedulePreviews() {
        if (!_uiState.value.showListImages) return
        val topics = _uiState.value.topics
        if (topics.isEmpty()) return

        val tidSet = topics.mapTo(LinkedHashSet()) { it.tid }
        previewJobs.keys.filter { it !in tidSet }.toList()
            .forEach { tid -> previewJobs.remove(tid)?.cancel() }

        // 只预取可见区 + 前方少量；不要整页 tid 入队（关图时本函数早退，开图时也控运存）
        val ordered = LinkedHashSet<String>()
        val visible = lastVisibleTids.filter { it in tidSet }
        visible.forEach { ordered.add(it) }
        val firstVis = topics.indexOfFirst { it.tid in visible.toSet() }.takeIf { it >= 0 } ?: 0
        val prefetchEnd = (firstVis + visible.size.coerceAtLeast(1) + PREFETCH_AHEAD)
            .coerceAtMost(topics.size)
        for (i in firstVis until prefetchEnd) ordered.add(topics[i].tid)

        for (tid in ordered) {
            if (tid.isBlank()) continue
            val topic = topics.firstOrNull { it.tid == tid }
            if (topic?.isForumShortcut == true) continue
            val cached = previewCache[tid]
            if (cached != null) {
                applyPreview(tid, cached)
                continue
            }
            if (previewJobs.containsKey(tid)) continue
            if (previewJobs.size >= MAX_PREVIEW_CONCURRENT) break
            startPreviewJob(tid)
        }
    }

    private fun startPreviewJob(tid: String) {
        val job = viewModelScope.launch {
            val urls = runCatching { previewApi.fetchPreviewUrls(tid) }.getOrDefault(emptyList())
            previewCache[tid] = urls
            applyPreview(tid, urls)
        }
        previewJobs[tid] = job
        job.invokeOnCompletion {
            previewJobs.remove(tid)
            if (_uiState.value.showListImages) schedulePreviews()
        }
    }

    private fun mergeCachedPreview(topic: TopicSummary): TopicSummary {
        if (topic.isForumShortcut) return topic.copy(previewUrls = emptyList())
        if (!_uiState.value.showListImages) return topic.copy(previewUrls = emptyList())
        if (topic.previewUrls.isNotEmpty()) {
            previewCache.putIfAbsent(topic.tid, topic.previewUrls)
            return topic
        }
        val cached = previewCache[topic.tid] ?: return topic
        return topic.copy(previewUrls = cached)
    }

    private fun applyPreview(tid: String, urls: List<String>) {
        if (!_uiState.value.showListImages) return
        val rawIdx = rawTopics.indexOfFirst { it.tid == tid }
        if (rawIdx >= 0) {
            val old = rawTopics[rawIdx]
            if (!old.isForumShortcut && old.previewUrls != urls) {
                val nextRaw = rawTopics.toMutableList()
                nextRaw[rawIdx] = old.copy(previewUrls = urls)
                rawTopics = nextRaw
            }
        }
        _uiState.update { state ->
            val idx = state.topics.indexOfFirst { it.tid == tid }
            if (idx < 0) return@update state
            val old = state.topics[idx]
            if (old.isForumShortcut) return@update state
            if (old.previewUrls == urls) return@update state
            val next = state.topics.toMutableList()
            next[idx] = old.copy(previewUrls = urls)
            state.copy(topics = next)
        }
    }

    private fun cancelAllPreviewJobs() {
        previewJobs.values.forEach { it.cancel() }
        previewJobs.clear()
    }

    override fun onCleared() {
        loadJob?.cancel()
        cancelAllPreviewJobs()
        super.onCleared()
    }

    companion object {
        private const val MAX_PREVIEW_CONCURRENT = 3
        private const val PREFETCH_AHEAD = 3
        private const val PREVIEW_CACHE_MAX = 60

        private fun filterTopics(
            topics: List<TopicSummary>,
            showForumShortcuts: Boolean,
        ): List<TopicSummary> {
            if (showForumShortcuts) return topics
            return topics.filterNot { it.isForumShortcut }
        }

        /** 透传站点原文：去掉 (ERROR:n)> / HTML 标签 / [后退] 等壳，不特判错误码。 */
        internal fun friendlyTopicListError(raw: String?): String {
            var text = raw?.trim().orEmpty().ifBlank { return "加载失败" }
            val gt = text.indexOf('>')
            if (gt >= 0 && text.substring(0, gt).contains("ERROR", ignoreCase = true)) {
                text = text.substring(gt + 1).trim()
            } else if (text.contains("ERROR", ignoreCase = true) && ':' in text) {
                text = text.substringAfter(':').trim().ifBlank { text }
            }
            text = text
                .replace(Regex("""<[^>]+>"""), "")
                .replace(Regex("""\[\s*后退\s*]"""), "")
                .replace(Regex("""\s+"""), " ")
                .trim()
            return text.ifBlank { "加载失败" }
        }

        fun factory(forum: Forum): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TopicListViewModel(forum) as T
            }
        }
    }
}
