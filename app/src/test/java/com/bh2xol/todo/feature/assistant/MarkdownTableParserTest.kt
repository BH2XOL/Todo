package com.bh2xol.todo.feature.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownTableParserTest {

    @Test
    fun `parses GFM table with alignments and escaped pipes`() {
        val md = """
            概览如下：

            | 任务 | 优先级 | 耗时 |
            | :--- | :---: | ---: |
            | A\|B 修复 | 高 | 15m |
            | 写文档 | 中 | 30m |

            - [x] 已完成项
            - [ ] 待办项
        """.trimIndent()

        val blocks = parseMarkdownBlocks(md)
        assertEquals(4, blocks.size)

        val para = blocks[0] as MdBlock.Paragraph
        assertEquals("概览如下：", para.text)

        val table = blocks[1] as MdBlock.Table
        assertEquals(listOf("任务", "优先级", "耗时"), table.headers)
        assertEquals(
            listOf(MdTableAlign.START, MdTableAlign.CENTER, MdTableAlign.END),
            table.alignments,
        )
        assertEquals(2, table.rows.size)
        assertEquals(listOf("A|B 修复", "高", "15m"), table.rows[0])
        assertEquals(listOf("写文档", "中", "30m"), table.rows[1])

        val checkDone = blocks[2] as MdBlock.CheckItem
        assertTrue(checkDone.checked)
        assertEquals("已完成项", checkDone.text)

        val checkTodo = blocks[3] as MdBlock.CheckItem
        assertFalse(checkTodo.checked)
        assertEquals("待办项", checkTodo.text)
    }

    @Test
    fun `normalizes short rows inside GFM table`() {
        val md = """
            | 列1 | 列2 | 列3 |
            | --- | --- | --- |
            | 只有一列 |
        """.trimIndent()

        val blocks = parseMarkdownBlocks(md)
        assertEquals(1, blocks.size)
        val table = blocks[0] as MdBlock.Table
        assertEquals(listOf("只有一列", "", ""), table.rows[0])
    }
}
