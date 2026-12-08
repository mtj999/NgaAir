package com.ngaair.client.ui.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.SessionSnapshot
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.forum.ForumCatalog
import com.ngaair.client.data.forum.ForumRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EditForumFavoritesUiState(
    val loggedIn: Boolean = false,
    val favorites: List<Forum> = emptyList(),
    val catalogCandidates: List<Forum> = emptyList(),
    val adding: Boolean = false,
    val addFilter: String = "",
    val busy: Boolean = false,
    val message: String? = null,
)

class EditForumFavoritesViewModel(
    private val repo: ForumRepository = NgaAirApp.instance.forumRepository,
) : ViewModel() {

    private val adding = MutableStateFlow(false)
    private val busy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    private val addFilter = MutableStateFlow("")

    private data class Core(
        val favorites: List<Forum>,
        val catalog: ForumCatalog?,
        val session: SessionSnapshot,
    )

    private val core = combine(
        repo.favorites,
        repo.catalog,
        NgaAirApp.instance.sessionRepository.session,
    ) { favorites, catalog, session ->
        Core(favorites, catalog, session)
    }

    private val uiFlags = combine(adding, busy, message, addFilter) { add, b, msg, filter ->
        UiFlags(add, b, msg, filter)
    }

    private data class UiFlags(
        val adding: Boolean,
        val busy: Boolean,
        val message: String?,
        val addFilter: String,
    )

    val uiState: StateFlow<EditForumFavoritesUiState> = combine(core, uiFlags) { c, f ->
        val favKeys = c.favorites.map { it.key }.toSet()
        val q = f.addFilter.trim()
        val candidates = c.catalog?.allForums.orEmpty()
            .asSequence()
            .filter { it.key !in favKeys }
            .filter {
                q.isEmpty() ||
                    it.name.contains(q, ignoreCase = true) ||
                    it.info.contains(q, ignoreCase = true)
            }
            .toList()
        EditForumFavoritesUiState(
            loggedIn = c.session.isLoggedIn,
            favorites = c.favorites,
            catalogCandidates = candidates,
            adding = f.adding,
            addFilter = f.addFilter,
            busy = f.busy,
            message = f.message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EditForumFavoritesUiState(),
    )

    init {
        viewModelScope.launch {
            NgaAirApp.instance.awaitSessionReady()
            val session = NgaAirApp.instance.sessionRepository.session.first()
            if (session.isLoggedIn) {
                repo.ensureFavorites(session.uid, forceNetwork = false)
            }
            if (repo.catalog.value == null) {
                repo.refresh(force = false)
            }
        }
    }

    fun setAdding(value: Boolean) {
        adding.value = value
        addFilter.value = ""
        message.value = null
    }

    fun setAddFilter(value: String) {
        addFilter.value = value
    }

    fun clearMessage() {
        message.value = null
    }

    fun resync() {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            message.value = null
            try {
                val uid = NgaAirApp.instance.sessionRepository.session.first().uid
                if (uid.isBlank()) {
                    message.value = "请先登录"
                    return@launch
                }
                repo.refreshFavorites(uid)
                message.value = "已重新同步"
            } catch (e: Exception) {
                message.value = e.message ?: "同步失败"
            } finally {
                busy.value = false
            }
        }
    }

    fun move(key: String, delta: Int) {
        if (busy.value) return
        viewModelScope.launch {
            val uid = NgaAirApp.instance.sessionRepository.session.first().uid
            if (uid.isBlank()) return@launch
            repo.moveFavorite(uid, key, delta)
        }
    }

    fun remove(forum: Forum) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            message.value = null
            try {
                val uid = NgaAirApp.instance.sessionRepository.session.first().uid
                if (uid.isBlank()) {
                    message.value = "请先登录"
                    return@launch
                }
                if (uiState.value.favorites.none { it.key == forum.key }) return@launch
                repo.toggleFavorite(uid, forum)
            } catch (e: Exception) {
                message.value = e.message ?: "取消收藏失败"
            } finally {
                busy.value = false
            }
        }
    }

    fun add(forum: Forum) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            message.value = null
            try {
                val uid = NgaAirApp.instance.sessionRepository.session.first().uid
                if (uid.isBlank()) {
                    message.value = "请先登录"
                    return@launch
                }
                if (uiState.value.favorites.any { it.key == forum.key }) return@launch
                repo.toggleFavorite(uid, forum)
            } catch (e: Exception) {
                message.value = e.message ?: "添加失败"
            } finally {
                busy.value = false
            }
        }
    }

    companion object {
        fun factory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return EditForumFavoritesViewModel() as T
            }
        }
    }
}
