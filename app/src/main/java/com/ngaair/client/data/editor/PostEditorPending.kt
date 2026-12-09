package com.ngaair.client.data.editor

/**
 * 编辑页路由不带正文参数（引用摘要可能很长）。
 * 进页前 [offer]，进页后 [take]；只保一次，不落盘。
 */
object PostEditorPending {
    private val lock = Any()
    private var target: PostEditorTarget? = null

    fun offer(value: PostEditorTarget) {
        synchronized(lock) { target = value }
    }

    fun take(): PostEditorTarget? {
        synchronized(lock) {
            val t = target
            target = null
            return t
        }
    }
}
