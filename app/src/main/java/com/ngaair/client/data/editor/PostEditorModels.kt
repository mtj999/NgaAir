package com.ngaair.client.data.editor

enum class PostEditorAction {
    NEW,
    REPLY,
    QUOTE,
    MODIFY,
}

data class PostEditorTarget(
    val action: PostEditorAction,
    val fid: String = "",
    val stid: String = "",
    val tid: String = "",
    val pid: String = "0",
    /**
     * 回复/引用对象展示用（输入框上方提示，不进可编辑正文）。
     * 回复某楼、引用时填作者名；底栏「回帖」留空表示回复本帖。
     */
    val quoteAuthor: String = "",
    val quoteAuthorId: String = "",
    val quoteContent: String = "",
    val quoteDate: String = "",
    /** 楼层号；≥0 时提示里可带 #N。 */
    val quoteLou: Int = -1,
)

data class PostEditorPrefill(
    val content: String,
    val subject: String,
    val auth: String,
    val attachUrl: String,
    val fid: String,
)

data class UploadedAttachment(
    val name: String,
    val check: String,
    val url: String,
)

data class PostSubmitResult(
    val message: String,
    val tid: String? = null,
)
