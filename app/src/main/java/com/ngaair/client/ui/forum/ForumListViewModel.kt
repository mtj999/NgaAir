package com.ngaair.client.ui.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.forum.ForumCatalog
import com.ngaair.client.data.forum.ForumRepository
import com.ngaair.client.data.settings.ForumNavKeys
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ForumListUiState(
    val loading: Boolean = false,
    val favorLoading: Boolean = false,
    val error: String? = null,
    val favorError: String? = null,
    val catalog: ForumCatalog? = null,
    val favorites: List<Forum> = emptyList(),
    val favoriteKeys: Set<String> = emptySet(),
    val loggedIn: Boolean = false,
    val mutatingFavorite: Boolean = false,
    val actionMessage: String? = null,
)

class ForumListViewModel(
    private val repo: ForumRepository = NgaAirApp.instance.forumRepository,
) : ViewModel() {

    private val mutating = MutableStateFlow(false)
    private val actionMessage = MutableStateFlow<String?>(null)

    private data class RepoSlice(
        val catalog: ForumCatalog?,
        val loading: Boolean,
        val favorLoading: Boolean,
        val error: String?,
        val favorError: String?,
        val favorites: List<Forum>,
        val loggedIn: Boolean,
    )

    private val repoSlice = combine(
        combine(
            repo.catalog,
            repo.loading,
            repo.favorLoading,
            repo.error,
            repo.favorError,
        ) { catalog, loading, favorLoading, error, favorError ->
            RepoPartial(catalog, loading, favorLoading, error, favorError)
        },
        repo.favorites,
        NgaAirApp.instance.sessionRepository.session,
    ) { partial, favorites, session ->
        RepoSlice(
            catalog = partial.catalog,
            loading = partial.loading,
            favorLoading = partial.favorLoading,
            error = partial.error,
            favorError = partial.favorError,
            favorites = favorites,
            loggedIn = session.isLoggedIn,
        )
    }

    private data class RepoPartial(
        val catalog: ForumCatalog?,
        val loading: Boolean,
        val favorLoading: Boolean,
        val error: String?,
        val favorError: String?,
    )

    val uiState: StateFlow<ForumListUiState> = combine(
        repoSlice,
        mutating,
        actionMessage,
    ) { slice, mut, msg ->
        ForumListUiState(
            loading = slice.loading,
            favorLoading = slice.favorLoading,
            error = slice.error,
            favorError = slice.favorError,
            catalog = slice.catalog,
            favorites = slice.favorites,
            favoriteKeys = slice.favorites.map { it.key }.toSet(),
            loggedIn = slice.loggedIn,
            mutatingFavorite = mut,
            actionMessage = msg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = run {
            val fav = NgaAirApp.instance.forumRepository.favorites.value
            val loggedIn = NgaAirApp.instance.sessionRepository.session.value.isLoggedIn
            ForumListUiState(
                catalog = NgaAirApp.instance.forumRepository.catalog.value,
                favorites = fav,
                favoriteKeys = fav.map { it.key }.toSet(),
                // 必须带上盘上登录态；默认 false 会先画「登录后同步」把本地收藏藏掉（空→有闪）
                loggedIn = loggedIn,
            )
        },
    )

    init {
        viewModelScope.launch {
            NgaAirApp.instance.awaitForumDiskReady()
            repo.refresh(force = false)
        }
        viewModelScope.launch {
            var prevUid: String? = null
            NgaAirApp.instance.sessionRepository.session.collect { session ->
                val uid = session.uid.trim()
                val loggedIn = session.isLoggedIn
                val prev = prevUid
                prevUid = if (loggedIn) uid else ""
                if (prev == null) return@collect
                when {
                    loggedIn && uid.isNotBlank() && uid != prev -> {
                        repo.clearFavorites()
                        repo.ensureFavorites(uid, forceNetwork = false)
                    }
                    !loggedIn && prev.isNotBlank() -> {
                        repo.clearFavorites()
                    }
                }
            }
        }
        // 登录同步收藏后补缺图（只下本地没有的）；落盘后 revision 推界面换掉占位
        viewModelScope.launch {
            repo.favorites.collect { favs ->
                val urls = favs.mapNotNull { it.iconUrl?.takeIf(String::isNotBlank) }
                if (urls.isNotEmpty()) {
                    NgaAirApp.instance.forumIconStore.prefetchMissing(urls)
                }
            }
        }
    }

    private var refreshJob: Job? = null

    fun refresh(force: Boolean = true) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            actionMessage.value = null
            repo.refresh(force = force)
            val session = NgaAirApp.instance.sessionRepository.session.first()
            if (session.isLoggedIn) {
                repo.ensureFavorites(session.uid, forceNetwork = force)
            }
            // 仅手动刷新：只补「当前开启分区」缺图，未开启大类不预取
            if (force) {
                val enabled = NgaAirApp.instance.settingsRepository.forumNavEnabledKeys.value
                NgaAirApp.instance.forumIconStore.prefetchMissing(
                    buildList {
                        if (ForumNavKeys.FAV in enabled) {
                            addAll(repo.favorites.value.mapNotNull { it.iconUrl?.takeIf(String::isNotBlank) })
                        }
                        val catalog = repo.catalog.value
                        if (catalog != null) {
                            catalog.categories.forEachIndexed { index, cat ->
                                val key = ForumNavKeys.category(index, cat.navKey)
                                if (key !in enabled) return@forEachIndexed
                                cat.groups.forEach { group ->
                                    group.forums.forEach { forum ->
                                        forum.iconUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    }
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    fun notifyNeedLoginForEdit() {
        actionMessage.value = "请先登录后再编辑收藏"
    }

    fun clearActionMessage() {
        actionMessage.value = null
    }

    fun toggleFavorite(forum: Forum) {
        if (!uiState.value.loggedIn) {
            actionMessage.value = "请先登录后再收藏版块"
            return
        }
        if (mutating.value) return
        viewModelScope.launch {
            mutating.value = true
            actionMessage.value = null
            val uid = NgaAirApp.instance.sessionRepository.session.first().uid
            actionMessage.value = repo.tryToggleFavorite(uid, forum)
            mutating.value = false
        }
    }

    companion object {
        fun factory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ForumListViewModel() as T
            }
        }
    }
}
