package io.github.md2backlog.renderer

import io.github.md2backlog.ast.Node
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * レンダラー直接のエスケープテスト。
 *
 * コンバータ経由（Markdown/Backlog 入力）では再現できない AST
 * （表セル内の `|`、行頭 `-` などを含む段落 Text）を直接構築して検証する。
 */
class RendererEscapeTest {

    private fun paragraph(text: String): Node.Document =
        Node.Document(listOf(Node.Paragraph(listOf(Node.Text(text)))))

    private fun table(vararg cells: String): Node.Document =
        Node.Document(
            listOf(
                Node.Table(
                    header = Node.TableRow(cells.map { Node.TableCell(listOf(Node.Text(it))) }),
                    rows = emptyList()
                )
            )
        )

    // -------------------------------------------------------------------------
    // MarkdownRenderer: 行頭ブロックマーカー・表セル
    // -------------------------------------------------------------------------

    @Test
    fun `markdown escapes leading hyphen`() {
        assertEquals("\\- item", MarkdownRenderer().render(paragraph("- item")).trim())
    }

    @Test
    fun `markdown escapes leading ordered list marker`() {
        assertEquals("1\\. item", MarkdownRenderer().render(paragraph("1. item")).trim())
    }

    @Test
    fun `markdown escapes leading pipe`() {
        assertEquals("\\| a | b", MarkdownRenderer().render(paragraph("| a | b")).trim())
    }

    @Test
    fun `markdown escapes pipe inside table cell`() {
        val firstLine = MarkdownRenderer().render(table("a2|a3", "b2")).lineSequence().first()
        assertEquals("| a2\\|a3 | b2 |", firstLine)
    }

    // -------------------------------------------------------------------------
    // BacklogRenderer: 行頭ブロックマーカー（誤認防止）／表セル（lossy）
    // -------------------------------------------------------------------------

    @Test
    fun `backlog does not escape leading pipe in paragraph`() {
        // `|` が特殊なのは表セル内だけ。段落では素のまま出す
        assertEquals("| a | b", BacklogRenderer().render(paragraph("| a | b")).trim())
    }

    @Test
    fun `backlog escapes leading bullet marker`() {
        // バックスラッシュ 2 つで、Backlog 上は箇条書きにならず `\` も残らない
        assertEquals("\\\\- not a bullet", BacklogRenderer().render(paragraph("- not a bullet")).trim())
    }

    @Test
    fun `backlog escapes table cell pipe with double backslash`() {
        // セル内の | は \\| にエスケープ（Backlog の表でセル区切りと誤認されない）
        val firstLine = BacklogRenderer().render(table("a2|a3", "b2")).lineSequence().first()
        assertEquals("| a2\\\\|a3 | b2 |", firstLine)
    }

    @Test
    fun `backlog escapes inline markup in text`() {
        // 各記号の前にバックスラッシュ 2 つ
        assertEquals("\\\\'\\\\'bold\\\\'\\\\'", BacklogRenderer().render(paragraph("''bold''")).trim())
    }
}
