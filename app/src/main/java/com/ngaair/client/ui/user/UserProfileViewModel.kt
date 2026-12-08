package com.ngaair.client.ui.user

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.topic.TopicListApi
import com.ngaair.client.data.topic.TopicSummary
import com.ngaair.client.data.topic.UserTopicKind
import com.ngaair.client.data.user.BlocklistApi
import com.ngaair.client.data.user.FollowApi
import com.ngaair.client.data.user.UserProfile
import com.ngaair.client.data.user.UserProfileApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UserProfileUiState(
    val uid: String,
    val profile: UserProfile? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val following: Boolean = false,
    val blocked: Boolean = false,
    val isSelf: Boolean = false,
    val actionBusy: Boolean = false,
    val topicKind: UserTopicKind = UserTopicKind.POSTS,
    val topics: List<TopicSummary> = emptyList(),
    val topicPage: Int = 1,
    val topicTotalPages: Int = 1,
    val topicsLoading: Boolean = false,
    val topicsError: String? = null,
)

class UserProfileViewModel(
    private val uid: String,
    private val hintName: String = "",
    private val profileApi: UserProfileApi = UserProfileApi(),
    private val followApi: FollowApi = FollowApi(),
    private val blockApi: BlocklistApi = BlocklistApi(),
    private val topicApi: TopicListApi = TopicListApi(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        UserProfileUiState(
            uid = uid,
            profile = if (hintName.isNotBlank()) {
                UserProfile(uid = uid, userName = hintName)
            } else {
                null
            },
        ),
    )
    val uiState: StateFlow<UserProfileUiState> = _uiState.asStateFlow()

    private var profileJob: Job? = null
    private var topicJob: Job? = null
    private var topicGeneration: Long = 0L
    private val cachedTopics = mutableMapOf<UserTopicKind, Pair<List<TopicSummary>, Pair<Int, Int>>>()

    init {
        refresh()
    }

    fun refresh() {
        profileJob?.cancel()
        profileJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                NgaAirApp.instance.awaitSessionReady()
                val selfUid = NgaAirApp.instance.sessionRepository.session.first().uid
                val isSelf = selfUid.isNotBlank() && selfUid == uid
                // 资料 / 关注 / 本机黑名单并行，少串行等待
                val (profile, following, blocked) = coroutineScope {
                    val profileDef = async {
                        profileApi.fetchProfile(uid)
                            ?: throw IllegalStateException("用户不存在或无法加载")
                    }
                    val followDef = async {
                        if (selfUid.isNotBlank() && !isSelf) {
                            runCatching { followApi.isFollowing(uid) }.getOrDefault(false)
                        } else {
                            false
                        }
                    }
                    val blockDef = async {
                        if (selfUid.isNotBlank()) {
                            NgaAirApp.instance.blocklistStore.blockedUids.first().contains(uid)
                        } else {
                            false
                        }
                    }
                    Triple(profileDef.await(), followDef.await(), blockDef.await())
                }
                cachedTopics.clear()
                _uiState.update {
                    it.copy(
                        profile = profile,
                        loading = false,
                        following = following,
                        blocked = blocked,
                        isSelf = isSelf,
                        error = null,
                    )
                }
                loadTopics(page = 1, kind = _uiState.value.topicKind, force = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(loading = false, error = e.message ?: "加载失败")
                }
            }
        }
    }

    fun setTopicKind(kind: UserTopicKind) {
        if (_uiState.value.topicKind == kind) return
        val cached = cachedTopics[kind]
        if (cached != null) {
            _uiState.update {
                it.copy(
                    topicKind = kind,
                    topics = cached.first,
                    topicPage = cached.second.first,
                    topicTotalPages = cached.second.second,
                    topicsLoading = false,
                    topicsError = null,
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                topicKind = kind,
                topics = emptyList(),
                topicPage = 1,
                topicTotalPages = 1,
                topicsError = null,
            )
        }
        loadTopics(page = 1, kind = kind, force = true)
    }

    fun loadTopicPage(page: Int) {
        loadTopics(page = page, kind = _uiState.value.topicKind, force = true)
    }

    private fun loadTopics(page: Int, kind: UserTopicKind, force: Boolean) {
        if (!force && _uiState.value.topicsLoading) return
        topicJob?.cancel()
        val generation = ++topicGeneration
        topicJob = viewModelScope.launch {
            _uiState.update {
                it.copy(topicsLoading = true, topicsError = null)
            }
            try {
                val reqPage = page.coerceAtLeast(1)
                val result = topicApi.fetchUserTopics(
                    authorId = uid,
                    page = reqPage,
                    kind = kind,
                )
                if (generation != topicGeneration) return@launch
                if (_uiState.value.topicKind != kind) return@launch
                // 搜索帖/回帖时 __ROWS 常只反映本页；满页则允许再翻一页探测
                if (result.topics.isEmpty() && reqPage > 1) {
                    val capped = (reqPage - 1).coerceAtLeast(1)
                    cachedTopics[kind]?.let { (list, _) ->
                        cachedTopics[kind] = list to (capped to capped)
                    }
                    _uiState.update {
                        it.copy(
                            topicTotalPages = capped,
                            topicsLoading = false,
                            topicsError = null,
                        )
                    }
                    loadTopics(page = capped, kind = kind, force = true)
                    return@launch
                }
                val reported = result.totalPages.coerceAtLeast(1)
                // searchpost 总页常不准：本页有数据就开放下一页探测，空页上面已收回
                val totalPages = if (result.topics.isNotEmpty()) {
                    maxOf(reported, reqPage + 1)
                } else {
                    reported
                }
                val safePage = result.page.coerceAtLeast(1)
                cachedTopics[kind] = result.topics to (safePage to totalPages)
                _uiState.update {
                    it.copy(
                        topics = result.topics,
                        topicPage = safePage,
                        topicTotalPages = totalPages,
                        topicsLoading = false,
                        topicsError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation != topicGeneration) return@launch
                if (_uiState.value.topicKind != kind) return@launch
                _uiState.update {
                    it.copy(
                        topicsLoading = false,
                        topicsError = e.message ?: "列表加载失败",
                    )
                }
            }
        }
    }

    fun toggleFollow(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val state = _uiState.value
            if (state.isSelf) {
                onResult(false, "不能关注自己")
                return@launch
            }
            val session = NgaAirApp.instance.sessionRepository.session.first()
            if (!session.isLoggedIn) {
                onResult(false, "请先登录")
                return@launch
            }
            _uiState.update { it.copy(actionBusy = true) }
            try {
                if (state.following) followApi.unfollow(uid) else followApi.follow(uid)
                val now = !state.following
                _uiState.update { it.copy(following = now, actionBusy = false) }
                onResult(true, if (now) "已关注" else "已取消关注")
            } catch (e: Exception) {
                _uiState.update { it.copy(actionBusy = false) }
                onResult(false, e.message ?: "操作失败")
            }
        }
    }

    fun toggleBlock(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val state = _uiState.value
            if (state.isSelf) {
                onResult(false, "不能拉黑自己")
                return@launch
            }
            val session = NgaAirApp.instance.sessionRepository.session.first()
            if (!session.isLoggedIn) {
                onResult(false, "请先登录")
                return@launch
            }
            val selfUid = session.uid
            val name = state.profile?.userName.orEmpty()
            _uiState.update { it.copy(actionBusy = true) }
            try {
                if (state.blocked) {
                    blockApi.removeUser(selfUid, uid)
                    NgaAirApp.instance.blocklistStore.remove(uid)
                } else {
                    blockApi.addUser(selfUid, uid, name)
                    NgaAirApp.instance.blocklistStore.add(uid)
                }
                val now = !state.blocked
                _uiState.update { it.copy(blocked = now, actionBusy = false) }
                onResult(true, if (now) "已加入黑名单" else "已移出黑名单")
            } catch (e: Exception) {
                _uiState.update { it.copy(actionBusy = false) }
                onResult(false, e.message ?: "操作失败")
            }
        }
    }

    override fun onCleared() {
        profileJob?.cancel()
        topicJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun factory(uid: String, hintName: String = ""): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return UserProfileViewModel(uid, hintName) as T
                }
            }
    }
}
