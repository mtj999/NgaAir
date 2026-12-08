package com.ngaair.client.data.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.ngaair.client.data.HtmlEntities
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.network.NgaJson
import com.ngaair.client.data.topic.PostContentParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset

/** 发帖 / 回帖 / 引用：预取鉴权、上传附件、提交正文。 */
class PostEditorApi {

    suspend fun fetchPrefill(target: PostEditorTarget): PostEditorPrefill = withContext(Dispatchers.IO) {
        val action = target.action.wireName()
        val urlBuilder = NgaUrls.POST.toHttpUrl().newBuilder()
            .addQueryParameter("lite", "js")
            .addQueryParameter("noprefix", "")
            .addQueryParameter("action", action)
        if (target.fid.isNotBlank()) urlBuilder.addQueryParameter("fid", target.fid)
        if (target.stid.isNotBlank() && target.stid != "0") {
            urlBuilder.addQueryParameter("stid", target.stid)
        }
        if (target.tid.isNotBlank()) urlBuilder.addQueryParameter("tid", target.tid)
        if (target.action != PostEditorAction.NEW) {
            urlBuilder.addQueryParameter("pid", target.pid.ifBlank { "0" })
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .get()
            .header("Referer", NgaUrls.BASE)
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            val text = NgaJson.decodeBytes(
                response.body?.bytes() ?: ByteArray(0),
                contentTypeCharset = response.body?.contentType()?.charset()?.name(),
            )
            if (!response.isSuccessful && text.isBlank()) {
                throw IllegalStateException("打开编辑器失败 HTTP ${response.code}")
            }
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
            val data = root.optJSONObject("data") ?: root
            val serverContent = data.optString("content").trim()
                .ifBlank { data.optString("post_content").trim() }
            val content = when (target.action) {
                // 引用块发送时再拼，预填不进输入框
                PostEditorAction.QUOTE -> ""
                PostEditorAction.REPLY -> {
                    if (serverContent.isBlank()) {
                        ""
                    } else {
                        PostContentParser.stripEditorReplyMeta(decodeLite(serverContent)).trim()
                    }
                }
                else -> if (serverContent.isNotBlank()) decodeLite(serverContent) else ""
            }
            PostEditorPrefill(
                content = content,
                subject = decodeLite(data.optString("subject")),
                auth = data.optString("auth").trim(),
                attachUrl = data.optString("attach_url").trim()
                    .ifBlank { NgaUrls.ATTACH_UPLOAD },
                fid = scalar(data, "fid").orEmpty()
                    .ifBlank { target.fid },
            )
        }
    }

    suspend fun uploadImage(
        bytes: ByteArray,
        auth: String,
        fid: String,
        attachUrl: String,
    ): UploadedAttachment = withContext(Dispatchers.IO) {
        require(auth.isNotBlank()) { "缺少附件鉴权，无法上传" }
        val jpeg = compressJpeg(bytes)
        val fileName = "img_${System.currentTimeMillis()}.jpg"
        val uploadEndpoint = attachUrl.trim().ifBlank { NgaUrls.ATTACH_UPLOAD }
        val url = if (uploadEndpoint.contains("?")) {
            "$uploadEndpoint&lite=js".toHttpUrl()
        } else {
            uploadEndpoint.toHttpUrl().newBuilder()
                .addQueryParameter("lite", "js")
                .build()
        }

        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "attachment_file1",
                fileName,
                jpeg.toRequestBody("image/jpeg".toMediaType()),
            )
            .addFormDataPart("attachment_file1_url_utf8_name", fileName)
            .addFormDataPart("fid", fid.ifBlank { "0" })
            .addFormDataPart("auth", auth)
            .addFormDataPart("func", "upload")
            .addFormDataPart("v2", "1")
            .addFormDataPart("lite", "js")
            .addFormDataPart("attachment_file1_auto_size", "")
            .addFormDataPart("attachment_file1_watermark", "")
            .addFormDataPart("attachment_file1_dscp", "")
            .addFormDataPart("attachment_file1_img", "1")
            .addFormDataPart("origin_domain", NgaUrls.HOST)
            .build()

        val request = Request.Builder()
            .url(url)
            .post(body)
            .header("Referer", NgaUrls.BASE)
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            val text = NgaJson.decodeBytes(response.body?.bytes() ?: ByteArray(0))
            val root = NgaJson.parseObject(text)
            if (root.has("error_code") && root.optInt("error_code") != 0) {
                val msg = NgaJson.firstErrorMessage(root)
                    ?: root.optString("error").ifBlank { "上传失败" }
                throw IllegalStateException(msg)
            }
            NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
            val data = root.optJSONObject("data") ?: root
            val name = data.optString("attachments").trim()
            val check = data.optString("attachments_check").trim()
            val fileUrl = data.optString("url").trim()
            if (name.isBlank() || check.isBlank()) {
                throw IllegalStateException("上传成功但未返回附件信息")
            }
            UploadedAttachment(name = name, check = check, url = fileUrl)
        }
    }

    suspend fun submit(
        target: PostEditorTarget,
        subject: String,
        content: String,
        auth: String,
        attachments: List<UploadedAttachment>,
        fidOverride: String = "",
        anonymous: Boolean = false,
    ): PostSubmitResult = withContext(Dispatchers.IO) {
        require(content.isNotBlank()) { "正文不能为空" }
        if (target.action == PostEditorAction.NEW && subject.isBlank()) {
            throw IllegalArgumentException("标题不能为空")
        }

        val postContent = if (target.action == PostEditorAction.QUOTE) {
            buildLocalQuote(target).trimEnd() + "\n" + content.trim()
        } else {
            content
        }

        val fid = fidOverride.ifBlank { target.fid }
        val form = FormBody.Builder(Charset.forName("GBK"))
            .add("step", "2")
            .add("action", target.action.wireName())
            .add("post_content", postContent)
            .add("lite", "js")
            .add("noprefix", "")

        if (subject.isNotBlank()) form.add("post_subject", subject)
        if (fid.isNotBlank()) form.add("fid", fid)
        if (target.stid.isNotBlank() && target.stid != "0") form.add("stid", target.stid)
        if (target.tid.isNotBlank()) form.add("tid", target.tid)
        if (target.action != PostEditorAction.NEW) {
            form.add("pid", target.pid.ifBlank { "0" })
        }
        if (auth.isNotBlank()) form.add("auth", auth)
        if (anonymous && target.action != PostEditorAction.MODIFY) {
            form.add("anony", "1")
        }

        if (attachments.isNotEmpty()) {
            val names = attachments.joinToString("\t") { it.name }
            val checks = attachments.joinToString("\t") { it.check }
            form.add("attachments", names)
            form.add("attachments_check", checks)
        }

        val request = Request.Builder()
            .url(NgaUrls.POST)
            .post(form.build())
            .header("Referer", NgaUrls.BASE)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            val text = NgaJson.decodeBytes(
                response.body?.bytes() ?: ByteArray(0),
                contentTypeCharset = response.body?.contentType()?.charset()?.name(),
            )
            parseSubmitResult(text, response.code)
        }
    }

    private fun parseSubmitResult(raw: String, httpCode: Int): PostSubmitResult {
        fun tidOf(data: JSONObject?): String? =
            scalar(data, "tid")
                ?: Regex("""tid[=:](\d+)""", RegexOption.IGNORE_CASE)
                    .find(raw)?.groupValues?.getOrNull(1)

        val root = runCatching { NgaJson.parseObject(raw) }.getOrNull()
        if (root != null) {
            val data = root.optJSONObject("data")
            // NGA 常把「发贴完毕」塞进 error；不能当失败。
            val errMsg = NgaJson.firstErrorMessage(root)
            if (errMsg != null) {
                if (isSubmitSuccessMessage(errMsg)) {
                    return PostSubmitResult(message = "发贴完毕", tid = tidOf(data))
                }
                throw IllegalStateException(
                    errMsg.substringAfter(':').trim().ifBlank { errMsg },
                )
            }
            val msg = data?.optString("0")?.trim().orEmpty()
                .ifBlank { root.optString("data").trim() }
                .ifBlank { "发贴完毕" }
            if (isSubmitSuccessMessage(msg)) {
                return PostSubmitResult(message = "发贴完毕", tid = tidOf(data))
            }
            if (msg.contains("失败") || msg.contains("错误") ||
                (msg.contains("不能") && !msg.contains("@提醒"))
            ) {
                throw IllegalStateException(msg)
            }
            return PostSubmitResult(message = msg, tid = tidOf(data))
        }

        // HTML 回落：经典客户端解析片段
        val startTag = "<span style='color:#aaa'>&gt;</span>"
        val start = raw.indexOf(startTag)
        val htmlMsg = if (start >= 0) {
            val from = start + startTag.length
            val end = raw.indexOf("<br/>", from).takeIf { it >= 0 } ?: raw.length
            raw.substring(from, end).trim()
        } else {
            ""
        }
        val message = htmlMsg.ifBlank { if (httpCode in 200..299) "发贴完毕" else "发帖失败" }
        if (isSubmitSuccessMessage(message)) {
            return PostSubmitResult(message = "发贴完毕", tid = tidOf(null))
        }
        if (httpCode !in 200..299) {
            throw IllegalStateException(message.ifBlank { "发帖失败 HTTP $httpCode" })
        }
        if (htmlMsg.isNotBlank() && !htmlMsg.contains("完毕")) {
            throw IllegalStateException(htmlMsg)
        }
        return PostSubmitResult(message = message, tid = tidOf(null))
    }

    private fun isSubmitSuccessMessage(msg: String): Boolean {
        val m = msg.trim()
        return m.contains("发贴完毕") ||
            m.contains("发帖完毕") ||
            m.contains("@提醒每24小时不能超过50个")
    }

    private fun buildLocalQuote(target: PostEditorTarget): String {
        val author = target.quoteAuthor.ifBlank { "匿名" }
        val uid = target.quoteAuthorId.ifBlank { "0" }
        val date = target.quoteDate
        val body = PostContentParser.stripEditorReplyMeta(target.quoteContent).trim()
        return buildString {
            append("[quote][pid=${target.pid},${target.tid},1]Reply[/pid] ")
            append("[b]Post by [uid=$uid]$author[/uid]")
            if (date.isNotBlank()) append(" ($date)")
            append(":[/b]\n\n")
            append(body)
            append("\n[/quote]\n")
        }
    }

    private fun compressJpeg(bytes: ByteArray, maxDim: Int = 2048): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (
            bounds.outWidth / (sample * 2) >= maxDim ||
            bounds.outHeight / (sample * 2) >= maxDim
        ) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            ?: return bytes
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    private fun PostEditorAction.wireName(): String = when (this) {
        PostEditorAction.NEW -> "new"
        PostEditorAction.REPLY -> "reply"
        PostEditorAction.QUOTE -> "quote"
        PostEditorAction.MODIFY -> "modify"
    }

    private fun scalar(obj: JSONObject?, key: String): String? {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null
        return when (val v = obj.get(key)) {
            is Number -> v.toLong().toString()
            is String -> v.trim().takeIf { it.isNotEmpty() }
            else -> v.toString().trim().takeIf { it.isNotEmpty() }
        }
    }

    private fun decodeLite(text: String): String = HtmlEntities.decode(text).trim()
}
