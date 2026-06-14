package io.github.md2backlog.parser

/**
 * Backlog 記法のブロック検出に使う正規表現と述語の単一の真実源。
 *
 * 行頭がブロック記法に該当するかの判定（`BacklogRenderer` の `\` 前置）と、
 * `BacklogParser` のブロック解析・段落終端判定が、ここで定義した同一の正規表現を
 * 共有する。リテラルを一箇所に集約することで、parser とエスケープ側の規則が
 * サイレントに乖離するのを防ぐ。
 */
internal object BacklogBlockMarkers {

    val HEADING_REGEX = Regex("^\\*{1,6} .+")
    val HR_REGEX = Regex("^-{4,}$")
    val CODE_BLOCK_START_REGEX = Regex("^\\{code(?::[^}]*)?\\}$")

    /**
     * 行頭が Backlog のブロック記法に該当するか判定する（エスケープ/警告用）。
     *
     * 行全体がブロックタグ（`{quote}` 等）の場合も含める。一方 `|` は含めない：
     * `|` が特殊なのは表セルの区切りとしてのみで、段落中の `|` は誤認されないため
     * （表セルの `|` は `BacklogRenderer.renderTableRow` 側で個別にエスケープする）。
     */
    fun isBlockLineStart(line: String): Boolean =
        HEADING_REGEX.matches(line) ||
            line.startsWith("- ") ||
            line.startsWith("+ ") ||
            line.startsWith("> ") ||
            HR_REGEX.matches(line) ||
            CODE_BLOCK_START_REGEX.matches(line) ||
            line == "{quote}" ||
            line == "{/quote}" ||
            line == "{/code}"
}
