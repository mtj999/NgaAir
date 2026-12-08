package com.ngaair.client.data.topic

/**
 * 正文语料测试入口：加载 classpath 资源；flatten/shape 委托主源码 [PostContentInspect]。
 */
object PostContentCorpus {

    fun loadUbb(resourceName: String): String {
        val stream = checkNotNull(
            javaClass.classLoader?.getResourceAsStream("post_corpus/$resourceName"),
        ) { "missing post_corpus/$resourceName" }
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    fun flatten(blocks: List<ContentBlock>): String = PostContentInspect.flatten(blocks)

    fun shape(blocks: List<ContentBlock>): String = PostContentInspect.shape(blocks)
}
