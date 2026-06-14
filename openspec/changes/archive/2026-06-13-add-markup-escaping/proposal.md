## Why

当初「Backlog 記法の `\`（`¥`）エスケープに両方向で対応する」前提で本変更を起こしたが、**実機検証の結果、この Wiki レンダラーには機能する `\` エスケープが存在しないことが判明した**（検証ログは `design.md`）。`\` は常にリテラル文字として表示され、`''` / `%%` / `{code}` / `[[` / 表の `|` といったインライン・表トークンを抑止できない。唯一、行頭ブロックマーカー（`*` `-` `+` `>`）は `\` を前置すると桁0からずれて誤認を防げるが、`\` 自体は表示に残る。

この事実により、エスケープで往復保全を担保できるのは **Markdown 出力側（CommonMark の `\` エスケープは実際に機能する）** に限られる。Backlog 出力側はブロックマーカーの誤認防止のみ可能で、インライン記法・表セルの `|` は原理的に lossy となる。

未対応のままだと以下が壊れる：

- **Backlog → Markdown**: `MarkdownRenderer` が特殊文字をエスケープせず、リテラルの `*` `_` `` ` `` `[` `|` 等が Markdown 記法に化ける。← **エスケープで解決可能（中核）**
- **Markdown → Backlog**: 段落テキストが行頭ブロックマーカーで始まると Backlog で見出し/箇条書きに化ける。← **`\` 前置で誤認防止（表示に `\` が残る）**
- **Markdown → Backlog（インライン・表セル）**: `''` `%%` `{code}` や表セルの `|` は Backlog でエスケープ不能。← **lossy 制約として文書化**

## What Changes

- **`MarkdownRenderer`（出力・中核）**: `Node.Text` 値が Markdown 特殊トークンに当たる箇所へ `\` を付与する。`\` 自身を最初に処理。表セル内の `|` を `\|` にエスケープ（GFM で機能する）。
- **`BacklogRenderer`（出力・部分対応）**: 段落として描画される各行の行頭が Backlog ブロックマーカー（`BacklogParser` の検出条件に一致）の場合、`\` を前置して誤認を防ぐ。インライン記法・表セルの `|` はエスケープしない（lossy）。
- **`BacklogParser`（変更なし）**: 実 Backlog が `\` を消費しない以上、パーサーも `\` をリテラルとして扱う現状の挙動が正しい。変更しない。
- **エスケープ除外**: `CodeBlock` / `InlineCode` の中身、URL（`href`/`src`）。
- **新規ケイパビリティ `markup-escaping`**: 上記ルールと lossy 制約を仕様化。
- **README**: 検証で判明した Backlog エスケープの実挙動と、本ツールの対応範囲・lossy 制約を明記。
- AST（`Node`）の変更は不要。

## Capabilities

### New Capabilities

- `markup-escaping`: Markdown ↔ Backlog 変換におけるエスケープ規則。Markdown 出力時の特殊文字エスケープ（機能する）、Backlog 出力時の行頭ブロックマーカー誤認防止（`\` 前置）、および Backlog のインライン記法・表セル `|` が lossy であることを定義する。

## Impact

- **ファイル**: `core/.../renderer/MarkdownRenderer.kt`、`core/.../renderer/BacklogRenderer.kt`、`core/src/commonTest/.../`（テスト追加）、`README.md`
- **AST / BacklogParser**: 変更なし
- **挙動変更**: これまで化けていた特殊文字の Markdown 出力が修正される。Backlog 出力では行頭ブロックマーカーに `\` が付く（表示に残るが構造は保たれる）。
- **既知の制約（lossy）**: Backlog 出力で `''` `%%` `{code}` `[[` および表セル内の `|` を含むリテラルテキストは、Backlog で記法に化けるか内容が変わる。Backlog 側にエスケープ手段が無いため回避不能。README に明記。
