package io.github.md2backlog.renderer

import io.github.md2backlog.ast.Node

/**
 * Node ツリーを Markdown テキストに変換するレンダラー。
 */
class MarkdownRenderer {

    fun render(document: Node.Document): String =
        renderBlocks(document.children)

    // ------------------------------------------------------------------
    // Block rendering
    // ------------------------------------------------------------------

    private fun renderBlocks(nodes: List<Node>): String =
        nodes.joinToString("\n\n") { renderBlock(it) }

    private fun renderBlock(node: Node): String = when (node) {
        is Node.Document -> renderBlocks(node.children)
        is Node.Heading -> "${"#".repeat(node.level)} ${renderInlineChildren(node.children)}"
        is Node.Paragraph -> escapeBlockLineStarts(renderInlineChildren(node.children))
        is Node.BlockQuote -> node.children.joinToString("\n") { "> ${renderBlock(it)}" }
        is Node.CodeBlock -> renderCodeBlock(node)
        is Node.BulletList -> node.items.joinToString("\n") { "- ${renderListContent(it)}" }
        is Node.OrderedList -> renderOrderedList(node)
        is Node.ListItem -> renderListContent(node)
        is Node.Table -> renderTable(node)
        is Node.HorizontalRule -> "---"
        else -> renderInline(node)
    }

    private fun renderCodeBlock(node: Node.CodeBlock): String {
        val header = if (node.lang != null) "```${node.lang}" else "```"
        return "$header\n${node.code}\n```"
    }

    private fun renderOrderedList(node: Node.OrderedList): String =
        node.items.mapIndexed { idx, item ->
            "${node.start + idx}. ${renderListContent(item)}"
        }.joinToString("\n")

    private fun renderListContent(item: Node.ListItem): String =
        item.children.joinToString("\n") { child ->
            when (child) {
                // リストアイテムの内容も行頭ブロックマーカーをエスケープする。
                // Markdown は `- # foo` を「リスト内の見出し」と解釈するため、トップレベル段落と
                // 同様に保護しないと往復でリテラルの記号が失われる。
                is Node.Paragraph -> escapeBlockLineStarts(renderInlineChildren(child.children))
                else -> renderBlock(child)
            }
        }

    private fun renderTable(table: Node.Table): String {
        val rows = buildList {
            add(renderTableRow(table.header))
            add("|${table.header.cells.joinToString("|") { "------" }}|")
            table.rows.forEach { add(renderTableRow(it)) }
        }
        return rows.joinToString("\n")
    }

    private fun renderTableRow(row: Node.TableRow): String =
        "| ${row.cells.joinToString(" | ") { escapeTableCell(renderInlineChildren(it.children)) }} |"

    // ------------------------------------------------------------------
    // Inline rendering
    // ------------------------------------------------------------------

    private fun renderInlineChildren(nodes: List<Node>): String =
        nodes.joinToString("") { renderInline(it) }

    private fun renderInline(node: Node): String = when (node) {
        is Node.Text -> escapeInline(node.value)
        is Node.Bold -> "**${renderInlineChildren(node.children)}**"
        is Node.Italic -> "*${renderInlineChildren(node.children)}*"
        is Node.Strikethrough -> "~~${renderInlineChildren(node.children)}~~"
        is Node.InlineCode -> "`${node.code}`"
        is Node.Link -> "[${renderInlineChildren(node.children)}](${node.href})"
        is Node.Image -> "![${node.alt}](${node.src})"
        is Node.LineBreak, is Node.SoftBreak -> "\n"
        else -> ""
    }

    // ------------------------------------------------------------------
    // Escaping
    // ------------------------------------------------------------------

    /**
     * インライン特殊文字をエスケープする。`\` を最初に処理して二重エスケープを防ぐ。
     * 対象は MarkdownRenderer が生成するインライン記号（`` ` `` `*` `_` `[` `]` `~`）。
     */
    private fun escapeInline(text: String): String = buildString {
        for (c in text) {
            when (c) {
                '\\', '`', '*', '_', '[', ']', '~' -> append('\\')
            }
            append(c)
        }
    }

    /** 表セル内の `|` をエスケープする（GFM のセル区切り誤認を防ぐ）。 */
    private fun escapeTableCell(text: String): String = text.replace("|", "\\|")

    /** 段落の各行について、行頭のブロックマーカーをエスケープする。 */
    private fun escapeBlockLineStarts(text: String): String =
        text.split("\n").joinToString("\n") { escapeLeadingBlockMarker(it) }

    /**
     * 行頭が Markdown ブロック記法に誤認される場合に `\` でエスケープする。
     * `*` / `_` / `~` 由来のマーカーはインラインエスケープ済みのため、ここでは扱わない。
     */
    private fun escapeLeadingBlockMarker(line: String): String = when {
        line.isEmpty() -> line
        // "1. " → "1\. " （番号付きリストの誤認を防ぐ）。lookahead で一致は数字＋区切りのみ
        MD_ORDERED_LIST.containsMatchIn(line) ->
            MD_ORDERED_LIST.replace(line) { "${it.groupValues[1]}\\${it.groupValues[2]}" }
        MD_ATX_HEADING.containsMatchIn(line) -> "\\$line"  // # 見出し
        line.startsWith(">") -> "\\$line"                  // > 引用
        line.startsWith("|") -> "\\$line"                  // | テーブル
        MD_BULLET.containsMatchIn(line) -> "\\$line"       // "- " / "+ " 箇条書き
        MD_SETEXT_OR_HR.matches(line) -> "\\$line"         // ===（setext H1）/ -（setext H2・水平線）
        else -> line
    }

    companion object {
        private val MD_ATX_HEADING = Regex("^#{1,6}(\\s|$)")
        private val MD_BULLET = Regex("^[-+]\\s")
        private val MD_ORDERED_LIST = Regex("^(\\d{1,9})([.)])(?=\\s)")

        // setext 見出しの下線（`=` 連続 = H1 / `-` 連続 = H2）と `---` 水平線。
        // 直前が段落行だと `Title` 改行 `===` が H1 に化けるため、記号のみの行をエスケープする。
        private val MD_SETEXT_OR_HR = Regex("^(=+|-+)\\s*$")
    }
}
