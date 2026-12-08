帖子正文语料（回归用）
====================
用途：修 UBB 解析时用真实怪帖片段做 must-contain / must-not，避免肉眼对帖。

加样例：
1. 新建 tid_<编号>_<简称>.ubb（contentRaw 片段即可，UTF-8）
2. 在 PostContentCorpusTest 的 CASES 里登记 mustContain / mustNotContain
3. 跑：gradlew :app:testDebugUnitTest --tests "*PostContentCorpus*"

约定：不为像素对齐叠分支；只保证关键内容不丢、标签不漏字。
