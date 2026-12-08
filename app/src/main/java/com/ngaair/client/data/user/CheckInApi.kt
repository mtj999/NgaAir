package com.ngaair.client.data.user

import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.network.NgaJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * 每日签到（站点协议最短路径）：
 * 1) check_in
 * 2) mission/get（event=1, type=1）
 * 3) 每个 mid → checkin_count_add
 */
class CheckInApi {

    suspend fun checkIn(): CheckInResult = withContext(Dispatchers.IO) {
        val uid = cookie("ngaPassportUid")
        val token = cookie("ngaPassportCid")

        val checkRoot = nuke(
            "__lib" to "check_in",
            "__act" to "check_in",
            "access_uid" to uid,
            "access_token" to token,
        )
        val err = NgaJson.firstErrorMessage(checkRoot)
        if (err != null && !alreadySigned(err)) {
            throw IllegalStateException(err.substringAfter(':').trim().ifBlank { err })
        }
        val already = err != null

        val tips = mutableListOf<String>()
        tips += rewardTips(checkRoot.opt("data"))

        var missionIdsFound = 0
        var missionClaimOk = 0
        val listRoot = nuke(
            "__lib" to "mission",
            "__act" to "get",
            "event" to "1",
            "type" to "1",
            "available" to "1",
            "access_uid" to uid,
            "access_token" to token,
        )
        if (NgaJson.firstErrorMessage(listRoot) == null) {
            val ids = missionIds(listRoot.opt("data")).take(20)
            missionIdsFound = ids.size
            for (mid in ids) {
                val claimRoot = nuke(
                    "__lib" to "mission",
                    "__act" to "checkin_count_add",
                    "mid" to mid,
                    "access_uid" to uid,
                    "access_token" to token,
                )
                if (NgaJson.firstErrorMessage(claimRoot) == null) {
                    missionClaimOk += 1
                    tips += rewardTips(claimRoot.opt("data"))
                }
            }
        }

        val missionClaimed = when {
            missionIdsFound == 0 -> true
            else -> missionClaimOk > 0
        }

        val base = if (already) "今日已签到" else tipText(checkRoot) ?: "签到成功"
        val got = tips.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val message = if (got.isEmpty()) base else "$base；${got.joinToString("、")}"
        CheckInResult(
            alreadySigned = already,
            missionClaimed = missionClaimed,
            message = message,
        )
    }

    private fun tipText(root: JSONObject): String? {
        when (val data = root.opt("data")) {
            is String -> return data.takeIf { it.isNotBlank() }
            is JSONObject -> {
                val v = data.opt("0")
                if (v is String && v.isNotBlank()) return v
            }
        }
        return null
    }

    /** 只取 reward 字段里的短文案。 */
    private fun rewardTips(node: Any?, depth: Int = 0, out: MutableList<String> = mutableListOf()): List<String> {
        if (node == null || depth > 4) return out
        when (node) {
            is JSONObject -> {
                when (val reward = node.opt("reward")) {
                    is JSONObject -> {
                        val keys = reward.keys()
                        while (keys.hasNext()) {
                            val v = reward.opt(keys.next())
                            if (v is String && v.isNotBlank()) out += v.trim()
                        }
                    }
                    is String -> if (reward.isNotBlank()) out += reward.trim()
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k == "detail" || k == "info" || k == "stat" || k == "raw_detail" || k == "stat_detail") {
                        continue
                    }
                    rewardTips(node.opt(k), depth + 1, out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) rewardTips(node.opt(i), depth + 1, out)
            }
        }
        return out
    }

    private fun missionIds(node: Any?, depth: Int = 0, out: MutableSet<String> = linkedSetOf()): Set<String> {
        if (node == null || depth > 4) return out
        when (node) {
            is JSONObject -> {
                when (val id = node.opt("id")) {
                    is Number -> out += id.toString()
                    is String -> if (id.isNotBlank()) out += id
                }
                val keys = node.keys()
                while (keys.hasNext()) missionIds(node.opt(keys.next()), depth + 1, out)
            }
            is JSONArray -> {
                for (i in 0 until node.length()) missionIds(node.opt(i), depth + 1, out)
            }
        }
        return out
    }

    private fun alreadySigned(message: String): Boolean {
        val m = message.lowercase()
        return m.contains("已经签到") ||
            m.contains("已签到") ||
            m.contains("重复签到") ||
            m.contains("今天已经") ||
            m.contains("签过到")
    }

    private fun cookie(name: String): String =
        NgaHttp.cookieJar.getValue(name) ?: throw IllegalStateException("未登录")

    private fun nuke(vararg fields: Pair<String, String>): JSONObject {
        val body = FormBody.Builder().apply {
            fields.forEach { (k, v) -> add(k, v) }
            add("__output", "8")
            add("__inchst", "UTF8")
        }.build()
        val request = Request.Builder()
            .url(NgaUrls.NUKE)
            .post(body)
            .header("Referer", NgaUrls.BASE)
            .header("Accept", "*/*")
            .build()
        NgaHttp.client.newCall(request).execute().use { response ->
            val text = NgaJson.decodeBytes(response.body?.bytes() ?: ByteArray(0))
            if (text.isBlank()) {
                throw IllegalStateException(
                    if (response.isSuccessful) "签到无响应" else "签到失败 HTTP ${response.code}",
                )
            }
            val root = NgaJson.parseObject(text)
            if (!response.isSuccessful) {
                val msg = NgaJson.firstErrorMessage(root)
                    ?.substringAfter(':')
                    ?.trim()
                    ?.ifBlank { null }
                throw IllegalStateException(msg ?: "签到失败 HTTP ${response.code}")
            }
            return root
        }
    }
}
