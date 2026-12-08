package com.ngaair.client.data.topic
import org.junit.Assert.*
import org.junit.Test
class CollapseHistoryStyleProbeTest {
  @Test fun corpus_fragment_keeps_styles() {
    val raw = PostContentCorpus.loadUbb("tid_43009225_collapse_history.ubb")
    val blocks = PostContentParser.parse(raw)
    val spans = mutableListOf<InlineSpan>()
    fun walk(list: List<ContentBlock>) {
      list.forEach { b ->
        when (b) {
          is ContentBlock.Text -> spans += b.spans
          is ContentBlock.Quote -> walk(b.blocks)
          is ContentBlock.Collapse -> walk(b.blocks)
          is ContentBlock.Headline -> walk(b.blocks)
          is ContentBlock.Aligned -> walk(b.blocks)
          is ContentBlock.ListBlock -> b.items.forEach { walk(it) }
          else -> Unit
        }
      }
    }
    walk(blocks)
    val summary = spans.filter { it.text.isNotBlank() }.joinToString("\n") {
      val t = it.text.replace("\n"," ").take(50)
      "c=${it.colorName}|b=${it.bold}|s=${it.strike}|i=${it.italic}|$t"
    }
    java.io.File("D:/nga/app/build/collapse_style_probe.txt").writeText(summary)
    assertTrue("crimson missing", spans.any { it.colorName.equals("crimson", true) })
    assertTrue("royalblue missing", spans.any { it.colorName.equals("royalblue", true) })
    assertTrue("strike missing", spans.any { it.strike })
    assertTrue("bold missing", spans.any { it.bold && it.text.contains("巫妖") })
  }
}
