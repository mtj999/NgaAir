package com.ngaair.client.ui.topic

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.forum.ForumIcons
import com.ngaair.client.data.forum.ForumSearchApi
import com.ngaair.client.data.history.SearchHistoryStore
import com.ngaair.client.data.settings.ReadingFontScale
import com.ngaair.client.data.topic.TopicListApi
import com.ngaair.client.data.topic.TopicSummary
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.common.PageJumpBar
import com.ngaair.client.ui.common.PageJumpBarStyle
import com.ngaair.client.ui.common.ngaFilledFieldColors
import com.ngaair.client.ui.forum.ForumIconImage
import com.ngaair.client.ui.forum.ForumItemMenu
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 三合一搜索：版块（forum.php 全站）/ 标题 / 正文（帖搜索接口）。 */
enum class SearchMode(val label: String) {
    FORUM("版块"),
    TITLE("标题"),
    CONTENT("正文"),
}

data class ForumSearchUiState(
    val query: String = "",
    val mode: SearchMode = SearchMode.TITLE,
    /** false=本版；true=全站（不带 fid/stid）。仅标题/正文且有版块上下文时有意义。 */
    val scopeAllSite: Boolean = false,
    val topics: List<TopicSummary> = emptyList(),
    val forumHits: List<Forum> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val loading: Boolean = false,
    val error: String? = null,
    /** 是否已发起过搜索（含版块模式）。 */
    val searched: Boolean = false,
    val showForumShortcuts: Boolean = false,
    val scrollToTopToken: Long = 0L,
)

class ForumSearchViewModel(
    private val forum: Forum,
    private val topicApi: TopicListApi = TopicListApi(),
    private val forumSearchApi: ForumSearchApi = ForumSearchApi(),
    private val historyStore: SearchHistoryStore = NgaAirApp.instance.searchHistoryStore,
) : ViewModel() {
    /** 无版块上下文（社区顶栏进来）时固定全站；默认模式为版块。 */
    private val forceAllSite: Boolean =
        forum.fid.isNullOrBlank() && (forum.stid.isNullOrBlank() || forum.stid == "0")

    private val initialMode = if (forceAllSite) SearchMode.FORUM else SearchMode.TITLE

    private val _uiState = MutableStateFlow(
        ForumSearchUiState(
            mode = initialMode,
            scopeAllSite = forceAllSite,
        ),
    )
    val uiState: StateFlow<ForumSearchUiState> = _uiState.asStateFlow()

    private var rawTopics: List<TopicSummary> = emptyList()

    val showScopeToggle: Boolean get() = !forceAllSite

    val historyKeywords: StateFlow<List<String>> = historyStore.keywords.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val favoriteKeys: StateFlow<Set<String>> = NgaAirApp.instance.forumRepository.favorites
        .map { list -> list.mapTo(LinkedHashSet()) { it.key } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _favorMessage = MutableStateFlow<String?>(null)
    val favorMessage: StateFlow<String?> = _favorMessage.asStateFlow()

    private var favorMutating = false
    private var searchJob: Job? = null

    fun clearFavorMessage() {
        _favorMessage.value = null
    }

    fun toggleFavorite(forum: Forum) {
        if (favorMutating) return
        viewModelScope.launch {
            val session = NgaAirApp.instance.sessionRepository.session.first()
            if (!session.isLoggedIn) {
                _favorMessage.value = "请先登录后再收藏版块"
                return@launch
            }
            favorMutating = true
            _favorMessage.value = null
            _favorMessage.value =
                NgaAirApp.instance.forumRepository.tryToggleFavorite(session.uid, forum)
            favorMutating = false
        }
    }

    fun setQuery(q: String) {
        _uiState.update { it.copy(query = q) }
    }

    fun setMode(mode: SearchMode) {
        _uiState.update { state ->
            if (state.mode == mode) return@update state
            state.copy(
                mode = mode,
                topics = emptyList(),
                forumHits = emptyList(),
                searched = false,
                loading = false,
                error = null,
                page = 1,
                totalPages = 1,
            )
        }
    }

    fun setScopeAllSite(v: Boolean) {
        if (forceAllSite) return
        _uiState.update { it.copy(scopeAllSite = v) }
    }

    fun setShowForumShortcuts(enabled: Boolean) {
        if (_uiState.value.showForumShortcuts == enabled) return
        _uiState.update {
            it.copy(
                showForumShortcuts = enabled,
                topics = filterTopics(rawTopics, enabled),
            )
        }
    }

    fun searchFromHistory(keyword: String) {
        val q = keyword.trim()
        if (q.isEmpty()) return
        _uiState.update { it.copy(query = q) }
        search(page = 1)
    }

    fun clearHistory() {
        viewModelScope.launch { historyStore.clear() }
    }

    fun removeHistory(keyword: String) {
        viewModelScope.launch { historyStore.remove(keyword) }
    }

    fun search(page: Int = 1, scrollTop: Boolean = true) {
        val state = _uiState.value
        val q = state.query.trim()
        if (q.isEmpty()) {
            _uiState.update { it.copy(error = "请输入关键词") }
            return
        }
        if (state.mode == SearchMode.FORUM) {
            searchForums(q)
            return
        }
        val allSite = state.scopeAllSite || forceAllSite
        val content = state.mode == SearchMode.CONTENT
        val pageNum = page.coerceAtLeast(1)
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null, searched = true) }
            if (pageNum == 1) {
                historyStore.record(q)
            }
            try {
                val result = topicApi.searchTopics(
                    fid = forum.fid.takeUnless { allSite },
                    stid = forum.stid.takeUnless { allSite },
                    page = pageNum,
                    searchKey = q,
                    searchContent = content,
                )
                rawTopics = result.topics
                val showShortcuts = _uiState.value.showForumShortcuts
                _uiState.update {
                    it.copy(
                        topics = filterTopics(rawTopics, showShortcuts),
                        forumHits = emptyList(),
                        page = result.page,
                        totalPages = result.totalPages,
                        loading = false,
                        error = null,
                        scrollToTopToken = if (scrollTop) it.scrollToTopToken + 1 else it.scrollToTopToken,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(loading = false, error = e.message ?: "搜索失败")
                }
            }
        }
    }

    private fun searchForums(q: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    loading = true,
                    error = null,
                    searched = true,
                    topics = emptyList(),
                )
            }
            historyStore.record(q)
            try {
                val catalog = NgaAirApp.instance.forumRepository.catalog.value
                val hits = forumSearchApi.search(q)
                    .map { it.enrichFrom(catalog) }
                _uiState.update {
                    it.copy(
                        forumHits = hits,
                        loading = false,
                        error = null,
                        scrollToTopToken = it.scrollToTopToken + 1,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        forumHits = emptyList(),
                        loading = false,
                        error = e.message ?: "版块搜索失败",
                    )
                }
            }
        }
    }

    private fun filterTopics(
        topics: List<TopicSummary>,
        showForumShortcuts: Boolean,
    ): List<TopicSummary> {
        if (showForumShortcuts) return topics
        return topics.filterNot { it.isForumShortcut }
    }

    companion object {
        fun factory(forum: Forum): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ForumSearchViewModel(forum) as T
                }
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumSearchScreen(
    forum: Forum,
    onBack: () -> Unit,
    onTopicClick: (TopicSummary) -> Unit,
    onForumClick: (Forum) -> Unit = {},
    viewModel: ForumSearchViewModel = viewModel(
        key = "search:${forum.key}",
        factory = ForumSearchViewModel.factory(forum),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.historyKeywords.collectAsStateWithLifecycle()
    val favoriteKeys by viewModel.favoriteKeys.collectAsStateWithLifecycle()
    val favorMessage by viewModel.favorMessage.collectAsStateWithLifecycle()
    val showForumShortcuts by NgaAirApp.instance.settingsRepository.showForumShortcuts
        .collectAsStateWithLifecycle(
            initialValue = NgaAirApp.instance.settingsRepository.showForumShortcuts.value,
        )
    val fontScale by NgaAirApp.instance.settingsRepository.readingFontScale
        .collectAsStateWithLifecycle(initialValue = ReadingFontScale.DEFAULT)
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(showForumShortcuts) {
        viewModel.setShowForumShortcuts(showForumShortcuts)
    }

    LaunchedEffect(state.scrollToTopToken) {
        if (state.scrollToTopToken > 0) listState.scrollToItem(0)
    }

    LaunchedEffect(favorMessage) {
        val msg = favorMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.clearFavorMessage()
    }

    val placeholder = when (state.mode) {
        SearchMode.FORUM -> "搜索版块"
        SearchMode.TITLE -> if (viewModel.showScopeToggle && !state.scopeAllSite) {
            "在本版搜标题"
        } else {
            "在全站搜标题"
        }
        SearchMode.CONTENT -> if (viewModel.showScopeToggle && !state.scopeAllSite) {
            "在本版搜正文"
        } else {
            "在全站搜正文"
        }
    }

    val showTopicPager = state.mode != SearchMode.FORUM &&
        state.searched &&
        state.topics.isNotEmpty()

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = {
                    val title = if (viewModel.showScopeToggle) {
                        "搜索 · ${forum.name}"
                    } else {
                        "搜索"
                    }
                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showTopicPager) {
                PageJumpBar(
                    page = state.page,
                    totalPages = state.totalPages,
                    style = PageJumpBarStyle.TOPIC_LIST,
                    onPrev = { viewModel.search(state.page - 1) },
                    onNext = { viewModel.search(state.page + 1) },
                    onJump = { viewModel.search(it) },
                    onRefresh = { viewModel.search(state.page, scrollTop = false) },
                    enabled = !state.loading,
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            TextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = NgaCardShape,
                colors = ngaFilledFieldColors(),
                placeholder = { Text(placeholder) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "清空")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.search(1) }),
            )

            Spacer(Modifier.height(10.dp))
            SearchModeSegment(
                selected = state.mode,
                onSelect = viewModel::setMode,
                modifier = Modifier.fillMaxWidth(),
            )

            // 搜索靠输入法键盘「搜索」键；下方不再放单独搜索按钮
            if (viewModel.showScopeToggle && state.mode != SearchMode.FORUM) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !state.scopeAllSite,
                        onClick = { viewModel.setScopeAllSite(false) },
                        label = { Text("本版") },
                    )
                    FilterChip(
                        selected = state.scopeAllSite,
                        onClick = { viewModel.setScopeAllSite(true) },
                        label = { Text("全站") },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            when {
                state.mode == SearchMode.FORUM -> {
                    ForumSearchBody(
                        hits = state.forumHits,
                        loading = state.loading,
                        searched = state.searched,
                        error = state.error,
                        history = history,
                        favoriteKeys = favoriteKeys,
                        onHistoryClick = viewModel::searchFromHistory,
                        onHistoryRemove = viewModel::removeHistory,
                        onHistoryClear = viewModel::clearHistory,
                        onForumClick = onForumClick,
                        onToggleFavorite = viewModel::toggleFavorite,
                    )
                }

                state.loading && state.topics.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                !state.searched -> {
                    SearchHistoryPane(
                        keywords = history,
                        emptyHint = "输入关键词搜索标题或正文",
                        onClick = viewModel::searchFromHistory,
                        onRemove = viewModel::removeHistory,
                        onClear = viewModel::clearHistory,
                    )
                }

                state.error != null && state.topics.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.onBackground)
                    }
                }

                state.topics.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("没有结果", color = MaterialTheme.ngaExtra.meta)
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(vertical = 0.dp),
                    ) {
                        itemsIndexed(
                            state.topics,
                            key = { i, t -> "${t.listKey}#$i" },
                        ) { _, topic ->
                            TopicRow(
                                topic = topic,
                                showImages = false,
                                fontScale = fontScale,
                                onClick = { onTopicClick(topic) },
                            )
                            HorizontalDivider(
                                thickness = NgaDimens.hairline,
                                color = MaterialTheme.ngaExtra.separator,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchModeSegment(
    selected: SearchMode,
    onSelect: (SearchMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    val border = MaterialTheme.ngaExtra.separator
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .border(NgaDimens.hairline, border, shape)
            .background(MaterialTheme.colorScheme.surface),
    ) {
        SearchMode.entries.forEachIndexed { index, mode ->
            val active = mode == selected
            if (index > 0) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(NgaDimens.hairline)
                        .background(border),
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        if (active) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                    )
                    .clickable { onSelect(mode) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (active) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                    },
                )
            }
        }
    }
}

@Composable
private fun ForumSearchBody(
    hits: List<Forum>,
    loading: Boolean,
    searched: Boolean,
    error: String?,
    history: List<String>,
    favoriteKeys: Set<String>,
    onHistoryClick: (String) -> Unit,
    onHistoryRemove: (String) -> Unit,
    onHistoryClear: () -> Unit,
    onForumClick: (Forum) -> Unit,
    onToggleFavorite: (Forum) -> Unit,
) {
    when {
        loading && hits.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        !searched -> {
            SearchHistoryPane(
                keywords = history,
                emptyHint = "输入关键词搜索全站版块（需登录）",
                onClick = onHistoryClick,
                onRemove = onHistoryRemove,
                onClear = onHistoryClear,
            )
        }
        error != null && hits.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(error, color = MaterialTheme.colorScheme.onBackground)
            }
        }
        hits.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("没有匹配的版块", color = MaterialTheme.ngaExtra.meta)
            }
        }
        else -> {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(hits, key = { it.key }) { forum ->
                    ForumHitRow(
                        forum = forum,
                        favorited = forum.key in favoriteKeys,
                        onClick = { onForumClick(forum) },
                        onToggleFavorite = { onToggleFavorite(forum) },
                    )
                    HorizontalDivider(
                        thickness = NgaDimens.hairline,
                        color = MaterialTheme.ngaExtra.separator,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ForumHitRow(
    forum: Forum,
    favorited: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    var menuOpen by remember(forum.key) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuOpen = true },
                )
                .padding(vertical = 10.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ForumIconImage(
                url = forum.iconUrl?.takeIf { it.isNotBlank() } ?: ForumIcons.placeholderUrl(),
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = forum.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (forum.info.isNotBlank()) {
                    Text(
                        text = forum.info,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.ngaExtra.meta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        ForumItemMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            favorited = favorited,
            onToggleFavorite = {
                menuOpen = false
                onToggleFavorite()
            },
        )
    }
}

@Composable
private fun SearchHistoryPane(
    keywords: List<String>,
    emptyHint: String,
    onClick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空搜索历史") },
            text = { Text("确定清空全部搜索历史吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClear()
                    },
                ) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            },
        )
    }
    if (keywords.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
            Text(
                text = emptyHint,
                modifier = Modifier.padding(top = 8.dp),
                color = MaterialTheme.ngaExtra.meta,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "搜索历史",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { confirmClear = true }) {
                Text("清空")
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            items(keywords, key = { it }) { word ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.ngaExtra.cardFill)
                        .clickable { onClick(word) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.ngaExtra.meta,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                    Text(
                        text = word,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(
                        onClick = { onRemove(word) },
                        modifier = Modifier.height(32.dp),
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "删除",
                            tint = MaterialTheme.ngaExtra.meta,
                        )
                    }
                }
            }
        }
    }
}
