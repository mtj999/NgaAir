package com.ngaair.client.ui.topic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.topic.FloorVoteState
import com.ngaair.client.data.topic.TopicDetailApi
import com.ngaair.client.data.topic.TopicFavorApi
import com.ngaair.client.data.topic.TopicFloor
import com.ngaair.client.data.topic.TopicRecommendApi
import com.ngaair.client.data.topic.TopicWarmup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TopicDetailUiState(
    val tid: String,
    val title: String,
    val forumName: String = "",
    val fid: String = "",
    val stid: String = "",
    val topicAuthorId: String = "",
    val topicAuthorName: String = "",
    val floors: List<TopicFloor> = emptyList(),
    val filterAuthorId: String? = null,
    val page: Int = 1,
    val pageSize: Int = 20,
    val totalPages: Int = 1,
    /** 楼层总数（含 0 楼）；未知为 0。最大楼层号 = totalRows - 1。 */
    val totalRows: Int = 0,
    val refreshing: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val initialLoading: Boolean = true,
    val scrollToPid: String? = null,
    val scrollToTopToken: Long = 0L,
    val topicFavored: Boolean = false,
    val locked: Boolean = false,
    /** 版头入口：只展示 0 楼，不翻页。 */
    val headerOnly: Boolean = false,
    /** read.php?pid= 单楼页：只展示该楼，不翻页。 */
    val pidOnly: Boolean = false,
) {
    val visibleFloors: List<TopicFloor>
        get() {
            val filter = filterAuthorId ?: return floors
            return floors.filter { it.authorId == filter }
        }

    /** 版头 / 单楼：禁底栏翻页。 */
    val lockPaging: Boolean
        get() = headerOnly || pidOnly
}

class TopicDetailViewModel(
    private val tid: String,
    initialTitle: String,
    private val anchorPid: String = "",
    private val anchorPage: Int = 1,
    private val headerOnly: Boolean = false,
    private val pidOnly: Boolean = false,
    private val api: TopicDetailApi = TopicDetailApi(),
    private val favorApi: TopicFavorApi = TopicFavorApi(),
    private val recommendApi: TopicRecommendApi = TopicRecommendApi(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TopicDetailUiState(
            tid = tid,
            title = initialTitle.ifBlank { "帖子" },
            headerOnly = headerOnly,
            pidOnly = pidOnly,
        ),
    )
    val uiState: StateFlow<TopicDetailUiState> = _uiState.asStateFlow()

    private var anchorConsumed = false
    /** 跳楼：页加载完成后按 lou 找 pid 再滚。 */
    private var pendingScrollLou: Int? = null
    /** 本会话赞踩态，翻页后叠回对应楼。 */
    private val voteOverlay = mutableMapOf<String, FloorVoteState>()
    private var loadJob: Job? = null

    init {
        if (pidOnly) {
            loadPidFloor(forceRefresh = false)
        } else {
            val pid = if (headerOnly) {
                null
            } else {
                anchorPid.trim().takeIf { it.isNotEmpty() && it != "0" }
            }
            // 整页按页码拉取；pid 只用于进页后滚楼（带 pid 请求会变成单楼页）
            // 版头：固定第 1 页，解析 onlyLouZero 只建 0 楼
            loadPage(
                page = if (headerOnly) 1 else anchorPage.coerceAtLeast(1),
                scrollTop = false,
                anchorPid = pid,
            )
        }
    }

    fun refresh() {
        // 首进转圈中点刷新：取消预热与当前请求再拉
        TopicWarmup.cancelDetail()
        if (pidOnly) {
            loadPidFloor(forceRefresh = true)
            return
        }
        loadPage(
            page = if (headerOnly) 1 else _uiState.value.page.coerceAtLeast(1),
            scrollTop = false,
            forceRefresh = true,
        )
    }

    /** 单楼页：read.php?pid=（可带 tid），只留目标楼。 */
    private fun loadPidFloor(forceRefresh: Boolean) {
        val cleanPid = anchorPid.trim()
        if (cleanPid.isEmpty() || cleanPid == "0") {
            _uiState.update {
                it.copy(
                    loading = false,
                    refreshing = false,
                    initialLoading = false,
                    error = "缺少楼层 id",
                )
            }
            return
        }
        if (_uiState.value.loading && !forceRefresh) return
        // 刷新：先取消当前请求再拉，避免卡住时再点刷新被吞掉
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val empty = _uiState.value.floors.isEmpty()
            _uiState.update {
                it.copy(
                    loading = !forceRefresh || empty,
                    refreshing = forceRefresh && !empty,
                    error = null,
                    initialLoading = empty,
                )
            }
            try {
                val result = api.fetchPage(
                    tid = tid,
                    page = 1,
                    pid = cleanPid,
                    onlyLouZero = false,
                )
                val matched = result.floors.filter { it.pid.trim() == cleanPid }
                val floors = (matched.ifEmpty { result.floors }).map { floor ->
                    val overlay = voteOverlay[floor.pid] ?: return@map floor
                    floor.copy(voteState = overlay)
                }
                _uiState.update {
                    it.copy(
                        tid = result.tid.ifBlank { it.tid },
                        title = result.title.ifBlank { it.title },
                        forumName = result.forumName.ifBlank { it.forumName },
                        fid = result.fid.ifBlank { it.fid },
                        stid = result.stid.ifBlank { it.stid },
                        topicAuthorId = result.authorId.ifBlank { it.topicAuthorId },
                        topicAuthorName = result.authorName.ifBlank { it.topicAuthorName },
                        floors = floors,
                        page = 1,
                        pageSize = floors.size.coerceAtLeast(1),
                        totalPages = 1,
                        totalRows = floors.size,
                        locked = result.locked,
                        loading = false,
                        refreshing = false,
                        initialLoading = false,
                        error = null,
                        scrollToPid = null,
                    )
                }
                recordHistory()
                refreshTopicFavored()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        initialLoading = false,
                        error = e.message ?: "加载失败",
                    )
                }
            }
        }
    }

    fun loadPage(
        page: Int,
        scrollTop: Boolean = true,
        forceRefresh: Boolean = false,
        anchorPid: String? = null,
    ) {
        val state = _uiState.value
        if (state.loading && !forceRefresh) return
        if ((headerOnly || pidOnly) && page > 1) return
        if (pidOnly) {
            loadPidFloor(forceRefresh = forceRefresh)
            return
        }
        // 刷新 / 翻页：先取消当前请求再拉，卡住时可再点刷新
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val empty = _uiState.value.floors.isEmpty()
            _uiState.update {
                it.copy(
                    loading = !forceRefresh || empty,
                    refreshing = forceRefresh && !empty,
                    error = null,
                    initialLoading = empty,
                )
            }
            try {
                val scrollTarget = if (!headerOnly && !anchorConsumed) {
                    anchorPid?.trim()?.takeIf { it.isNotEmpty() && it != "0" }
                } else {
                    null
                }
                val pageNum = if (headerOnly) 1 else page.coerceAtLeast(1)
                val warmed = if (!forceRefresh) {
                    TopicWarmup.takeDetail(
                        tid = tid,
                        page = pageNum,
                        pid = null,
                        onlyLouZero = headerOnly,
                    )
                } else {
                    null
                }
                // 详情始终拉整页，不带 pid；版头 onlyLouZero 在解析时就丢掉非 0 楼
                var result = warmed ?: api.fetchPage(
                    tid = tid,
                    page = pageNum,
                    pid = null,
                    onlyLouZero = headerOnly,
                )
                if (scrollTarget != null &&
                    result.floors.none { it.pid.trim() == scrollTarget }
                ) {
                    // 页码不准：用 pid 探测真实页码，再拉整页（探测结果本身常是单楼）
                    val probe = api.fetchPage(tid = tid, page = 1, pid = scrollTarget)
                    val realPage = probe.page.coerceAtLeast(1)
                    result = if (
                        probe.floors.size > 1 &&
                        probe.floors.any { it.pid.trim() == scrollTarget }
                    ) {
                        probe
                    } else {
                        api.fetchPage(tid = tid, page = realPage, pid = null)
                    }
                }
                if (scrollTarget != null) anchorConsumed = true
                val floors = result.floors.map { floor ->
                    val overlay = voteOverlay[floor.pid] ?: return@map floor
                    floor.copy(voteState = overlay)
                }
                val louTarget = if (headerOnly) null else pendingScrollLou
                pendingScrollLou = null
                val scrollPidFromLou = louTarget?.let { lou ->
                    floors.firstOrNull { it.lou == lou }?.pid?.trim()
                        ?.takeIf { it.isNotEmpty() && it != "0" }
                }
                val scrollPid = scrollTarget?.takeIf { target ->
                    floors.any { it.pid.trim() == target }
                } ?: scrollPidFromLou
                _uiState.update {
                    it.copy(
                        title = result.title.ifBlank { it.title },
                        forumName = result.forumName.ifBlank { it.forumName },
                        fid = result.fid.ifBlank { it.fid },
                        stid = result.stid.ifBlank { it.stid },
                        topicAuthorId = result.authorId.ifBlank { it.topicAuthorId },
                        topicAuthorName = result.authorName.ifBlank { it.topicAuthorName },
                        floors = floors,
                        page = result.page.coerceAtLeast(1),
                        pageSize = result.pageSize.coerceAtLeast(1),
                        totalPages = result.totalPages.coerceAtLeast(1),
                        totalRows = result.totalRows.coerceAtLeast(0),
                        locked = result.locked,
                        loading = false,
                        refreshing = false,
                        initialLoading = false,
                        error = null,
                        scrollToPid = scrollPid,
                        scrollToTopToken = if (scrollTop && scrollPid == null) {
                            it.scrollToTopToken + 1
                        } else {
                            it.scrollToTopToken
                        },
                    )
                }
                recordHistory()
                refreshTopicFavored()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        initialLoading = false,
                        error = e.message ?: "加载失败",
                    )
                }
            }
        }
    }

    /**
     * 跳到指定楼：本帖优先本页滚楼，否则带 pid 拉页；跨帖由界面导航。
     * @return true 表示已在本帖处理；false 表示需打开其他帖。
     */
    fun openPidInThisTopic(pid: String, pageHint: Int? = null): Boolean {
        val clean = pid.trim()
        if (clean.isEmpty() || clean == "0") return true
        // 跳楼前去掉只看作者，否则目标可能不在 visibleFloors 里滚不到
        _uiState.update { it.copy(filterAuthorId = null) }
        val local = _uiState.value.floors.firstOrNull { it.pid.trim() == clean }
        if (local != null) {
            _uiState.update { it.copy(scrollToPid = clean) }
            return true
        }
        // API 带 pid 会定位到所在页；页码以响应 __PAGE 为准（pageHint 可忽略）
        anchorConsumed = false
        loadPage(
            page = pageHint?.coerceAtLeast(1) ?: 1,
            scrollTop = false,
            forceRefresh = true,
            anchorPid = clean,
        )
        return true
    }

    fun consumeScrollToPid() {
        _uiState.update { it.copy(scrollToPid = null) }
    }

    /** 滚顶只执行一次，避免进子页返回时 LaunchedEffect 重跑又滚到顶。 */
    fun consumeScrollToTopToken() {
        if (_uiState.value.scrollToTopToken == 0L) return
        _uiState.update { it.copy(scrollToTopToken = 0L) }
    }

    /** 按楼层号跳页；若目标已在本页则滚到该楼。 */
    fun jumpToLou(lou: Int) {
        if (headerOnly || pidOnly) return
        val target = lou.coerceAtLeast(0)
        _uiState.update { it.copy(filterAuthorId = null) }
        val state = _uiState.value
        val local = state.floors.firstOrNull { it.lou == target }
        if (local != null) {
            val pid = local.pid.trim()
            if (pid.isNotEmpty() && pid != "0") {
                _uiState.update { it.copy(scrollToPid = pid) }
                return
            }
        }
        val pageSize = state.pageSize.coerceAtLeast(1)
        pendingScrollLou = target
        loadPage(page = (target / pageSize) + 1, scrollTop = false)
    }

    fun toggleAuthorFilter(authorId: String) {
        _uiState.update {
            val next = if (it.filterAuthorId == authorId) null else authorId
            it.copy(filterAuthorId = next)
        }
    }

    fun filterOnlyOp() {
        val op = _uiState.value.topicAuthorId
        if (op.isBlank()) return
        _uiState.update {
            it.copy(filterAuthorId = if (it.filterAuthorId == op) null else op)
        }
    }

    fun clearAuthorFilter() {
        _uiState.update { it.copy(filterAuthorId = null) }
    }

    fun unfavorTopic(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                favorApi.remove(tid)
                _uiState.update { it.copy(topicFavored = false) }
                onResult(true, "已取消收藏")
            } catch (e: Exception) {
                onResult(false, e.message ?: "取消收藏失败")
            }
        }
    }

    fun favorTopicTo(folderId: String, folderName: String = "", onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                favorApi.add(tid, folder = folderId)
                _uiState.update { it.copy(topicFavored = true) }
                val label = folderName.ifBlank { if (folderId.isBlank()) "默认收藏夹" else "收藏夹" }
                onResult(true, "已收藏到$label")
            } catch (e: Exception) {
                onResult(false, e.message ?: "收藏失败")
            }
        }
    }

    /**
     * @param up true=赞(value=1)，false=踩(value=-1)
     */
    fun voteFloor(pid: String, up: Boolean, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val floor = _uiState.value.floors.firstOrNull { it.pid == pid }
            if (floor == null) {
                onResult(false, "楼层不存在")
                return@launch
            }
            try {
                val value = if (up) 1 else -1
                val delta = recommendApi.vote(tid = tid, pid = pid, value = value)
                val nextState = when {
                    up && delta > 0 -> FloorVoteState.UP
                    !up && delta < 0 -> FloorVoteState.DOWN
                    else -> FloorVoteState.NONE
                }
                voteOverlay[pid] = nextState
                _uiState.update { state ->
                    state.copy(
                        floors = state.floors.map { f ->
                            if (f.pid != pid) f
                            else f.copy(score = f.score + delta, voteState = nextState)
                        },
                    )
                }
                onResult(true, "")
            } catch (e: Exception) {
                onResult(false, e.message ?: "操作失败")
            }
        }
    }

    private fun recordHistory() {
        viewModelScope.launch {
            val s = _uiState.value
            NgaAirApp.instance.browseHistoryStore.record(
                tid = tid,
                title = s.title,
                forumName = s.forumName,
                authorName = s.topicAuthorName,
            )
        }
    }

    /** 打开帖子后探测是否已收藏（默认夹第 1 页）。 */
    private fun refreshTopicFavored() {
        viewModelScope.launch {
            val favored = runCatching { favorApi.isFavored(tid) }.getOrDefault(false)
            _uiState.update { it.copy(topicFavored = favored) }
        }
    }

    companion object {
        fun factory(
            tid: String,
            title: String,
            anchorPid: String = "",
            anchorPage: Int = 1,
            headerOnly: Boolean = false,
            pidOnly: Boolean = false,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TopicDetailViewModel(
                        tid = tid,
                        initialTitle = title,
                        anchorPid = anchorPid,
                        anchorPage = anchorPage,
                        headerOnly = headerOnly,
                        pidOnly = pidOnly,
                    ) as T
                }
            }
    }
}
