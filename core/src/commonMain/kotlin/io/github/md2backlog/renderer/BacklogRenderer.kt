package io.github.md2backlog.renderer

import io.github.md2backlog.ast.Node
import io.github.md2backlog.parser.BacklogBlockMarkers

/**
 * Node ツリーを Backlog 記法テキストに変換するレンダラー。
 */
class BacklogRenderer {

    fun render(document: Node.Document): String =
        renderBlocks(document.children)

    // ------------------------------------------------------------------
    // Block rendering
    // ------------------------------------------------------------------

    private fun renderBlocks(nodes: List<Node>): String {
        val filtered = nodes.filter { it !is Node.HorizontalRule }
        return buildString {
            filtered.forEachIndexed { index, node ->
                if (index > 0) {
                    append(if (filtered[index - 1] is Node.Heading) "\n" else "\n\n")
                }
                append(renderBlock(node))
            }
        }
    }

    private fun renderBlock(node: Node): String = when (node) {
        is Node.Document -> renderBlocks(node.children)
        is Node.Heading -> "${"*".repeat(node.level)} ${renderInlineChildren(node.children)}"
        is Node.Paragraph -> escapeBlockLineStarts(renderInlineChildren(node.children))
        is Node.BlockQuote -> "{quote}\n${renderBlocks(node.children)}\n{/quote}"
        is Node.CodeBlock -> renderCodeBlock(node)
        is Node.BulletList -> renderBulletList(node)
        is Node.OrderedList -> renderOrderedList(node)
        is Node.ListItem -> renderListItem(node, "- ", 1)
        is Node.Table -> renderTable(node)
        is Node.HorizontalRule -> "----"
        else -> renderInline(node)
    }

    private fun renderCodeBlock(node: Node.CodeBlock): String {
        val backlogLang = when (node.lang?.lowercase()) {
            "java" -> "java"
            "cs", "csharp", "c#" -> "cs"
            else -> null
        }
        val header = if (backlogLang != null) "{code:$backlogLang}" else "{code}"
        return "$header\n${node.code}\n{/code}"
    }

    private fun renderBulletList(node: Node.BulletList, level: Int = 1): String {
        val prefix = "-".repeat(level) + " "
        return node.items.joinToString("\n") { renderListItem(it, prefix, level) }
    }

    private fun renderOrderedList(node: Node.OrderedList, level: Int = 1): String {
        val prefix = "+".repeat(level) + " "
        return node.items.joinToString("\n") { renderListItem(it, prefix, level) }
    }

    private fun renderListItem(item: Node.ListItem, prefix: String, level: Int): String =
        item.children.joinToString("\n") { child ->
            when (child) {
                // 項目の途中で改行するとリストが途切れるため、ソフト改行は空白にする
                is Node.Paragraph -> prefix + renderInlineChildren(child.children, softBreak = " ")
                is Node.BulletList -> renderBulletList(child, level + 1)
                is Node.OrderedList -> renderOrderedList(child, level + 1)
                is Node.CodeBlock -> renderCodeBlock(child)
                else -> prefix + renderBlock(child)
            }
        }

    private fun renderTable(table: Node.Table): String {
        val rows = buildList {
            add(renderTableRow(table.header))
            table.rows.forEach { add(renderTableRow(it)) }
        }
        return rows.joinToString("\n")
    }

    private fun renderTableRow(row: Node.TableRow): String =
        "| ${row.cells.joinToString(" | ") { escapeTableCellPipe(renderInlineChildren(it.children)) }} |"

    /**
     * 表セル内のパイプを `\\|`（バックスラッシュ 2 つ）にエスケープする。
     * Backlog の表ではこの形でセル区切りと誤認されず、リテラルの `|` として表示される。
     * Markdown 由来の `\|` は一度 `|` に正規化してから付与し、二重付与（`\\\|`）を防ぐ。
     */
    private fun escapeTableCellPipe(text: String): String =
        text.replace("\\|", "|").replace("|", "\\\\|")

    // ------------------------------------------------------------------
    // Inline rendering
    // ------------------------------------------------------------------

    private fun renderInlineChildren(nodes: List<Node>, softBreak: String = "\n"): String =
        mergeAdjacentText(nodes).joinToString("") { renderInline(it, softBreak) }

    /**
     * 隣接する Text ノードを 1 つに結合する。
     *
     * Markdown パーサーは `''` などの記号を複数の Text ノードに分割することがある。
     * 結合してから [escapeInline] にかけることで、ノード境界をまたぐ連続記号も正しく
     * エスケープできる。
     */
    private fun mergeAdjacentText(nodes: List<Node>): List<Node> {
        val result = mutableListOf<Node>()
        val sb = StringBuilder()
        for (node in nodes) {
            if (node is Node.Text) {
                sb.append(node.value)
            } else {
                if (sb.isNotEmpty()) {
                    result.add(Node.Text(sb.toString()))
                    sb.clear()
                }
                result.add(node)
            }
        }
        if (sb.isNotEmpty()) result.add(Node.Text(sb.toString()))
        return result
    }

    private fun renderInline(node: Node, softBreak: String = "\n"): String = when (node) {
        is Node.Text -> escapeInline(node.value)
        is Node.Bold -> "''${renderInlineChildren(node.children, softBreak)}''"
        is Node.Italic -> "'''${renderInlineChildren(node.children, softBreak)}'''"
        is Node.Strikethrough -> "%%${renderInlineChildren(node.children, softBreak)}%%"
        is Node.InlineCode -> "{code}${node.code}{/code}"
        is Node.Link -> {
            // [[...]] は 1 行に収める必要があるため、ソフト改行は空白にする
            val text = renderInlineChildren(node.children, softBreak = " ")
            // リンクテキストと URL が同じ場合は [[url]] 形式で出力（二重 URL を避ける）
            if (text == node.href) "[[${node.href}]]" else "[[$text:${node.href}]]"
        }
        is Node.Image -> "[[${node.alt}:${node.src}]]"
        is Node.LineBreak -> "\n"
        is Node.SoftBreak -> softBreak
        else -> ""
    }

    // ------------------------------------------------------------------
    // Escaping
    // ------------------------------------------------------------------

    /**
     * テキスト中の Backlog インライン記号をエスケープし、記法への誤変換を防ぐ。
     *
     * 各記号の前にバックスラッシュ 2 つ（`\\`）を付ける。Backlog では `\\` + 記号が
     * 「記号そのもの（記法化しない）」として表示され、`\` も表示に残らない。
     * `|` は表セル内でのみ意味を持つため、ここ（段落等のテキスト）では扱わない。
     */
    private fun escapeInline(text: String): String {
        if (text.isEmpty()) return text
        var result = text
        // インラインコード記法 {code}...{/code} を壊す（中括弧の前に \\ を付与）
        result = result.replace("{/code}", "\\\\{/code\\\\}").replace("{code}", "\\\\{code\\\\}")
        // 連続記号（'' 太字 / %% 打消し / [[ リンク）を1文字ずつエスケープ
        result = escapeRuns(result, '\'')
        result = escapeRuns(result, '%')
        result = escapeRuns(result, '[')
        return result
    }

    /**
     * `ch` が 2 文字以上連続する箇所を、各文字の前にバックスラッシュ 2 つ（`\\ch`）を
     * 付けてエスケープする。Backlog のエスケープはバックスラッシュ 1 つでは
     * 記法化を防げないため `\\` を使う（例: `%%` → `\\%\\%`）。
     * 単独の `ch`（例: アポストロフィ "don't"、"50%"）は記法にならないため対象外。
     */
    private fun escapeRuns(text: String, ch: Char): String {
        if (!text.contains("$ch$ch")) return text
        return buildString {
            var i = 0
            while (i < text.length) {
                if (text[i] == ch) {
                    var j = i
                    while (j < text.length && text[j] == ch) j++
                    if (j - i >= 2) repeat(j - i) { append("\\\\"); append(ch) } else append(ch)
                    i = j
                } else {
                    append(text[i])
                    i++
                }
            }
        }
    }

    /**
     * 段落の各行について、行頭が Backlog ブロック記法に誤認される場合に
     * バックスラッシュ 2 つ（`\\`）を前置する。
     *
     * Backlog では `\\` + 記号が「記号そのもの（記法化しない）」として表示され、
     * `\` も表示に残らないため、見出し・箇条書き・引用などへの誤認をクリーンに防げる。
     */
    private fun escapeBlockLineStarts(text: String): String =
        text.split("\n").joinToString("\n") { line ->
            if (BacklogBlockMarkers.isBlockLineStart(line)) "\\\\$line" else line
        }
}
