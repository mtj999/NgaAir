package com.ngaair.client.data.topic

/** 发帖客户端类型（来自楼层 from_client 首段码）。 */
enum class PostClientDevice {
    ANDROID,
    IOS,
    WINDOWS_PHONE,
    DESKTOP,
}

fun parsePostClientDevice(fromClient: String): PostClientDevice {
    val code = fromClient.trim().substringBefore(' ').trim()
    return when (code) {
        "8", "100" -> PostClientDevice.ANDROID
        "1", "7", "101" -> PostClientDevice.IOS
        "9", "103" -> PostClientDevice.WINDOWS_PHONE
        else -> PostClientDevice.DESKTOP
    }
}
