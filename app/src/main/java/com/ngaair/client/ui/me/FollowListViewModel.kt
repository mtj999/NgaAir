package com.ngaair.client.ui.me

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.user.FollowApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FollowListMode {
    FOLLOWING,
    FANS,
}

data class FollowListUiState(
    val mode: FollowListMode,
    val users: List<FollowApi.FollowUser> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val actionBusyUid: String? = null,
)

class FollowListViewModel(
    private val mode: FollowListMode,
    private val followApi: FollowApi = FollowApi(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(FollowListUiState(mode = mode))
    val uiState: StateFlow<FollowListUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadPage(1)
    }

    fun refresh() {
        loadPage(_uiState.value.page.coerceAtLeast(1), forceRefresh = true)
    }

    fun loadPage(page: Int, forceRefresh: Boolean = false) {
        val state = _uiState.value
        if (state.loading && !forceRefresh && state.users.isNotEmpty()) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val empty = _uiState.value.users.isEmpty()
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
                            users = emptyList(),
                        )
                    }
                    return@launch
                }
                val pageNum = page.coerceAtLeast(1)
                val users = when (mode) {
                    FollowListMode.FOLLOWING -> followApi.listFollowing(pageNum)
                    FollowListMode.FANS -> followApi.listFans(pageNum)
                }
                // 接口常不给总页：有数据则至少允许再翻一页，空页则停在当前或回退
                val totalPages = when {
                    users.isNotEmpty() -> (pageNum + 1).coerceAtLeast(pageNum)
                    pageNum > 1 -> pageNum - 1
                    else -> 1
                }
                val effectivePage = if (users.isEmpty() && pageNum > 1) pageNum - 1 else pageNum
                val effectiveUsers = if (users.isEmpty() && pageNum > 1) {
                    when (mode) {
                        FollowListMode.FOLLOWING -> followApi.listFollowing(effectivePage)
                        FollowListMode.FANS -> followApi.listFans(effectivePage)
                    }
                } else {
                    users
                }
                _uiState.update {
                    it.copy(
                        users = effectiveUsers,
                        page = effectivePage,
                        totalPages = totalPages.coerceAtLeast(effectivePage),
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

    fun unfollow(uid: String, onResult: (Boolean, String) -> Unit) {
        if (mode != FollowListMode.FOLLOWING || uid.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(actionBusyUid = uid) }
            try {
                followApi.unfollow(uid)
                _uiState.update { state ->
                    state.copy(
                        users = state.users.filterNot { it.uid == uid },
                        actionBusyUid = null,
                    )
                }
                onResult(true, "已取消关注")
            } catch (e: Exception) {
                _uiState.update { it.copy(actionBusyUid = null) }
                onResult(false, e.message ?: "取消关注失败")
            }
        }
    }

    companion object {
        fun factory(mode: FollowListMode): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FollowListViewModel(mode) as T
                }
            }
    }
}
