package com.ngaair.client.data.user

data class UserProfile(
    val uid: String,
    val userName: String,
    val group: String = "",
    val fame: Float = 0f,
    val postCount: Int = 0,
    val money: Int = 0,
    val avatarUrl: String = "",
    val title: String = "",
    val regDateSec: Long = 0L,
    val ipLoc: String = "",
    val followNum: Int = 0,
    val followByNum: Int = 0,
    val likeCount: Int = 0,
    val giftCount: Int = 0,
    val isVip: Boolean = false,
    val isAdmin: Boolean = false,
    val muted: Boolean = false,
    val signature: String = "",
)
