package com.ngaair.client.data.user

/** 一次签到（含任务领取）的结果。 */
data class CheckInResult(
    /** 服务端提示今日已签过（非本次新签）。 */
    val alreadySigned: Boolean,
    /**
     * 任务侧是否已处理完：领到至少一个，或无可领任务。
     * 有任务但全部领取失败则为 false。
     */
    val missionClaimed: Boolean,
    val message: String,
)
