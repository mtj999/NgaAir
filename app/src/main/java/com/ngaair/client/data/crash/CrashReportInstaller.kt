package com.ngaair.client.data.crash

/**
 * 按偏好挂载/卸下未捕获异常落盘。
 * 关闭时恢复原先 handler，并清空本地报告。
 * 启动时由 Application IO 灌盘后调用 [apply]，避免主线程 runBlocking 读设置。
 */
object CrashReportInstaller {
    @Volatile
    private var installed = false
    private var previous: Thread.UncaughtExceptionHandler? = null

    fun apply(enabled: Boolean, store: CrashReportStore) {
        synchronized(this) {
            if (enabled) {
                if (!installed) {
                    previous = Thread.getDefaultUncaughtExceptionHandler()
                    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                        runCatching { store.writeCrash(throwable, thread.name) }
                        previous?.uncaughtException(thread, throwable)
                    }
                    installed = true
                }
            } else {
                if (installed) {
                    Thread.setDefaultUncaughtExceptionHandler(previous)
                    previous = null
                    installed = false
                }
                runCatching { store.clearAll() }
            }
        }
    }
}
