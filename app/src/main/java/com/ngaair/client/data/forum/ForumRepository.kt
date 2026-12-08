package com.ngaair.client.data.forum

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 版块目录 / 收藏：启动与返回只读本地；手动刷新（或切号/增删收藏）才拉网。
 */
class ForumRepository(
    private val cache: ForumCatalogCache,
    private val favorCache: ForumFavoritesCache,
    private val orderStore: ForumFavoriteOrderStore,
    private val catalogApi: ForumCatalogApi = ForumCatalogApi(),
    private val favorApi: ForumFavorApi = ForumFavorApi(),
) {
    private val mutex = Mutex()

    private val _catalog = MutableStateFlow<ForumCatalog?>(null)
    val catalog: StateFlow<ForumCatalog?> = _catalog.asStateFlow()

    private val _favorites = MutableStateFlow<List<Forum>>(emptyList())
    val favorites: StateFlow<List<Forum>> = _favorites.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _favorLoading = MutableStateFlow(false)
    val favorLoading: StateFlow<Boolean> = _favorLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _favorError = MutableStateFlow<String?>(null)
    val favorError: StateFlow<String?> = _favorError.asStateFlow()

    /**
     * 进程内已灌好该 uid 的收藏（本地或拉网）。
     * 冷启动只读盘也会置位，避免首屏后再读盘跳一次。
     */
    private var favorHydratedUid: String? = null

    /**
     * App 启动：只读本地目录 + 当前账号收藏，不打网。
     * 目录与收藏同一锁内一次灌入，首屏避免「空 → 再排」。
     */
    suspend fun warmFromDisk(uid: String = "") {
        mutex.withLock {
            if (_catalog.value == null) {
                cache.read()?.let { _catalog.value = it }
            }
            val id = uid.trim()
            if (id.isBlank()) {
                if (_favorites.value.isNotEmpty()) {
                    _favorites.value = emptyList()
                }
                favorHydratedUid = null
                return
            }
            if (favorHydratedUid == id && _favorites.value.isNotEmpty()) return
            val cached = favorCache.read(id) ?: emptyList()
            // 盘上收藏列表本身即顺序（与 NGAPlus 单份缓存一致）
            publishFavoritesIfChanged(enrichFavorites(cached, _catalog.value))
            favorHydratedUid = id
        }
    }

    /**
     * - force=false：只保证内存有本地目录，不打网。
     * - force=true：手动刷新——拉网并覆盖本地。
     */
    suspend fun refresh(force: Boolean = false) {
        mutex.withLock {
            if (_catalog.value == null) {
                cache.read()?.let { _catalog.value = it }
            }
            if (!force) return
            fetchCatalogLocked()
        }
    }

    private suspend fun fetchCatalogLocked() {
        _loading.value = true
        _error.value = null
        try {
            val fetched = catalogApi.fetchCatalog()
            _catalog.value = fetched.catalog
            cache.write(fetched.rawJson)
            _error.value = null
        } catch (e: Exception) {
            if (_catalog.value == null) {
                _error.value = e.message ?: "加载版块失败"
            }
        } finally {
            _loading.value = false
        }
    }

    /**
     * - forceNetwork=false：只读本机收藏缓存，**不打网**。
     * - forceNetwork=true：手动刷新 / 切号 / 增删后——拉网覆盖。
     */
    suspend fun ensureFavorites(
        uid: String,
        forceNetwork: Boolean = false,
    ) {
        val id = uid.trim()
        if (id.isBlank()) {
            clearFavorites()
            return
        }
        mutex.withLock {
            if (!forceNetwork && favorHydratedUid == id && _favorites.value.isNotEmpty()) {
                return
            }
            // 先读盘立刻出列表；冷启动通常已由 warmFromDisk 灌过
            if (_favorites.value.isEmpty() || favorHydratedUid != id) {
                val cached = favorCache.read(id)
                if (cached != null) {
                    publishFavoritesIfChanged(enrichFavorites(cached, _catalog.value))
                } else if (favorHydratedUid != id) {
                    publishFavoritesIfChanged(emptyList())
                }
                favorHydratedUid = id
            }
            if (!forceNetwork) return
            refreshFavoritesLocked(id)
        }
    }

    suspend fun refreshFavorites(uid: String) {
        mutex.withLock { refreshFavoritesLocked(uid.trim()) }
    }

    /** 退出登录 / 切走账号后清空内存展示。 */
    fun clearFavorites() {
        _favorites.value = emptyList()
        _favorError.value = null
        _favorLoading.value = false
        favorHydratedUid = null
    }

    /** 本机上下移；不调排序 API。以内存列表为序，写回收藏缓存。 */
    suspend fun moveFavorite(uid: String, key: String, delta: Int) {
        val id = uid.trim()
        if (id.isBlank() || key.isBlank() || delta == 0) return
        mutex.withLock {
            val current = _favorites.value.toMutableList()
            if (current.isEmpty()) return
            val from = current.indexOfFirst { it.key == key }
            if (from < 0) return
            val to = (from + delta).coerceIn(0, current.lastIndex)
            if (to == from) return
            val item = current.removeAt(from)
            current.add(to, item)
            _favorites.value = current
            favorCache.write(id, current)
            orderStore.replace(id, current.map { it.key })
            favorHydratedUid = id
        }
    }

    private suspend fun refreshFavoritesLocked(uid: String) {
        if (uid.isBlank()) {
            clearFavorites()
            return
        }
        val showSpinner = _favorites.value.isEmpty()
        if (showSpinner) _favorLoading.value = true
        try {
            val list = enrichFavorites(favorApi.listFavorites(), _catalog.value)
            val ordered = publishOrdered(uid, list)
            val changed = publishFavoritesIfChanged(ordered)
            if (changed) {
                favorCache.write(uid, ordered)
            }
            favorHydratedUid = uid
            _favorError.value = null
        } catch (e: Exception) {
            if (_favorites.value.isEmpty()) {
                _favorError.value = e.message ?: "收藏加载失败"
            }
        } finally {
            _favorLoading.value = false
        }
    }

    suspend fun toggleFavorite(uid: String, forum: Forum) {
        val keyed = _favorites.value.any { it.key == forum.key }
        if (keyed) {
            favorApi.remove(forum)
        } else {
            favorApi.add(forum)
        }
        // 增删后以服务端为准拉一次并写盘
        mutex.withLock { refreshFavoritesLocked(uid.trim()) }
    }

    /**
     * 切换收藏；失败时刷新列表对齐服务端。
     * @return 失败文案；成功 null
     */
    suspend fun tryToggleFavorite(uid: String, forum: Forum): String? {
        return try {
            toggleFavorite(uid, forum)
            null
        } catch (e: Exception) {
            runCatching { refreshFavorites(uid) }
            e.message ?: "收藏操作失败"
        }
    }

    /** 拉网后：优先保留当前内存顺序（与盘上缓存一致），新项追加，再写回。 */
    private suspend fun publishOrdered(uid: String, list: List<Forum>): List<Forum> {
        val preferred = _favorites.value.map { it.key }
        val order = orderStore.reconcile(
            uid = uid,
            serverKeys = list.map { it.key },
            preferredLocal = preferred,
        )
        return orderStore.sort(order, list)
    }

    /** 只有收藏列表真实变化时才推送 UI。 */
    private fun publishFavoritesIfChanged(next: List<Forum>): Boolean {
        if (_favorites.value == next) return false
        _favorites.value = next
        return true
    }

    /** 收藏接口常不带图标，用目录里的官方图标补上。 */
    private fun enrichFavorites(favorites: List<Forum>, catalog: ForumCatalog?): List<Forum> {
        if (favorites.isEmpty()) return favorites
        return favorites.map { it.enrichFrom(catalog) }
    }
}
