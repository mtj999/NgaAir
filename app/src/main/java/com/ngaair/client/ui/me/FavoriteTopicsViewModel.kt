package com.ngaair.client.ui.me

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.topic.TopicFavorApi
import com.ngaair.client.data.topic.TopicFavorFolder
import com.ngaair.client.data.topic.TopicSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FavoriteTopicsUiState(
    val folders: List<TopicFavorFolder> = emptyList(),
    val folderId: String = "",
    val topics: List<TopicSummary> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val actionBusyTid: String? = null,
)

class FavoriteTopicsViewModel(
    private val favorApi: TopicFavorApi = TopicFavorApi(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(FavoriteTopicsUiState())
    val uiState: StateFlow<FavoriteTopicsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var foldersJob: Job? = null

    init {
        refreshFoldersAndPage()
    }

    fun refresh() {
        refreshFoldersAndPage(forceTopics = true)
    }

    fun selectFolder(folderId: String) {
        if (_uiState.value.folderId == folderId) return
        _uiState.update {
            it.copy(
                folderId = folderId,
                topics = emptyList(),
                page = 1,
                totalPages = 1,
                error = null,
            )
        }
        loadPage(1, forceRefresh = true)
    }

    fun createFolder(name: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val id = favorApi.createFolder(name)
                val folders = favorApi.listFolders()
                val selectId = id.ifBlank {
                    folders.firstOrNull { it.name == name.trim() }?.id.orEmpty()
                }
                _uiState.update {
                    it.copy(
                        folders = folders,
                        folderId = selectId,
                        topics = emptyList(),
                        page = 1,
                        totalPages = 1,
                    )
                }
                loadPage(1, forceRefresh = true)
                onResult(true, "已创建收藏夹")
            } catch (e: Exception) {
                onResult(false, e.message ?: "创建失败")
            }
        }
    }

    fun loadPage(page: Int, forceRefresh: Boolean = false) {
        val state = _uiState.value
        if (state.loading && !forceRefresh && state.topics.isNotEmpty()) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val empty = _uiState.value.topics.isEmpty()
            _uiState.update {
                it.copy(
                    loading = !forceRefresh || empty,
                    refreshing = forceRefresh && !empty,
                    error = null,
                )
            }
            try {
                NgaAirApp.instance.awaitSessionReady()
                val session = NgaAirApp.instance.sessionRepository.session.first()
                if (!session.isLoggedIn) {
                    _uiState.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            error = "请先登录",
                            topics = emptyList(),
                        )
                    }
                    return@launch
                }
                val folderId = _uiState.value.folderId
                val result = favorApi.list(page = page.coerceAtLeast(1), folder = folderId)
                _uiState.update {
                    it.copy(
                        topics = result.topics,
                        page = result.page.coerceAtLeast(1),
                        totalPages = result.totalPages.coerceAtLeast(1),
                        loading = false,
                        refreshing = false,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = e.message ?: "加载失败",
                    )
                }
            }
        }
    }

    fun unfavor(tid: String, onResult: (Boolean, String) -> Unit) {
        if (tid.isBlank()) return
        viewModelScope.launch {
            val folderId = _uiState.value.folderId
            _uiState.update { it.copy(actionBusyTid = tid) }
            try {
                favorApi.remove(tid, folder = folderId)
                _uiState.update { state ->
                    state.copy(
                        topics = state.topics.filterNot { it.tid == tid },
                        actionBusyTid = null,
                    )
                }
                onResult(true, "已取消收藏")
            } catch (e: Exception) {
                _uiState.update { it.copy(actionBusyTid = null) }
                onResult(false, e.message ?: "取消收藏失败")
            }
        }
    }

    private fun refreshFoldersAndPage(forceTopics: Boolean = false) {
        foldersJob?.cancel()
        foldersJob = viewModelScope.launch {
            try {
                NgaAirApp.instance.awaitSessionReady()
                val session = NgaAirApp.instance.sessionRepository.session.first()
                if (!session.isLoggedIn) {
                    _uiState.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            error = "请先登录",
                            topics = emptyList(),
                            folders = emptyList(),
                        )
                    }
                    return@launch
                }
                val folders = runCatching { favorApi.listFolders() }
                    .getOrElse {
                        listOf(TopicFavorFolder(id = "", name = "默认收藏夹", isDefault = true))
                    }
                val keepId = _uiState.value.folderId
                val folderId = folders.firstOrNull { it.id == keepId }?.id
                    ?: folders.firstOrNull { it.isDefault }?.id.orEmpty()
                _uiState.update { it.copy(folders = folders, folderId = folderId) }
                loadPage(
                    page = if (forceTopics) _uiState.value.page.coerceAtLeast(1) else 1,
                    forceRefresh = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = e.message ?: "加载失败",
                    )
                }
            }
        }
    }

    companion object {
        fun factory(): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FavoriteTopicsViewModel() as T
                }
            }
    }
}
