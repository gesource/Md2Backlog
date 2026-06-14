## ADDED Requirements

### Requirement: Markdown 出力時の特殊文字エスケープ
`MarkdownRenderer` は、`Node.Text` の値が Markdown 特殊トークンに当たる箇所へバックスラッシュ `\` を付与しなければならない（SHALL）。エスケープ文字 `\` 自身を最初に処理し、二重エスケープを防ぐこと。エスケープ対象は描画文脈に依存する（インライン全域 / 段落行頭 / 表セル）。

#### Scenario: インライン強調記号のエスケープ
- **WHEN** `Node.Text("これは *リテラル* です")` を段落として描画する
- **THEN** `*` がエスケープされ（`これは \*リテラル\* です`）、Markdown レンダリング時に斜体化しない

#### Scenario: 段落行頭ブロックトークンのエスケープ
- **WHEN** `Node.Text("# 見出しではない")` を段落として描画する
- **THEN** 行頭 `#` がエスケープされ、Markdown で見出しにならない

#### Scenario: 表セル内パイプのエスケープ
- **WHEN** セル内容が `a2|a3` の表を描画する
- **THEN** 出力は `| a2\|a3 | ... |` となり、セルが分割されない

#### Scenario: バックスラッシュ自身のエスケープ
- **WHEN** `Node.Text("path C:\\temp")` を描画する
- **THEN** バックスラッシュが `\\` にエスケープされる

#### Scenario: 行頭でない記号は過剰エスケープしない
- **WHEN** `Node.Text("a # b")`（`#` が行頭でない）を描画する
- **THEN** `#` はエスケープされない

### Requirement: Backlog 出力時の行頭ブロックマーカー誤認防止
`BacklogRenderer` は、段落として描画される各行の行頭が Backlog のブロック検出条件に一致する場合、`\` を前置してブロック誤認を防がなければならない（SHALL）。検出条件は `BacklogParser` のブロック判定に正確に一致させること。

#### Scenario: 行頭ハイフンの誤認防止
- **WHEN** `Node.Text("- これは箇条書きではない")` を段落として描画する
- **THEN** 出力は `\- これは箇条書きではない` となり、Backlog で箇条書きにならない

#### Scenario: 見出しマーカーの誤認防止
- **WHEN** `Node.Text("* これは見出しではない")` を段落として描画する（`^\*{1,6} .+` に一致）
- **THEN** 出力は `\* これは見出しではない` となり、Backlog で見出しにならない

#### Scenario: 見出し条件に一致しない場合はエスケープしない
- **WHEN** `Node.Text("*強調*")`（`* ` の形でなく見出し条件に不一致）を描画する
- **THEN** 行頭 `*` はエスケープされない

#### Scenario: 引用内段落も対象
- **WHEN** 引用ブロック内の段落が `Node.Text("> ネスト引用ではない")` を含む
- **THEN** 行頭 `>` がエスケープされる

### Requirement: Backlog 出力のインライン記法・表セルは lossy
`BacklogRenderer` は、Backlog にエスケープ手段が無いインライン記法トークン（`''` `%%` `{code}` `[[`）および表セル内の `|` を**エスケープしない**（SHALL NOT escape）。これらを含むリテラルテキストは Backlog で記法化・セル分割が起こりうる既知の制約とし、README に明記すること。

#### Scenario: インライン記号は素出力
- **WHEN** `Node.Text("使い方は ''こう''")` を段落として描画する
- **THEN** `''` はエスケープされず素のまま出力される（Backlog で太字化する既知の制約）

#### Scenario: 表セル内パイプは素出力
- **WHEN** セル内容が `a2|a3` の表を Backlog 記法で描画する
- **THEN** `|` はエスケープされない（Backlog でセル分割する既知の制約）

### Requirement: BacklogParser のバックスラッシュ非消費
`BacklogParser` は、`\`（U+005C）および `¥`（U+00A5）を特殊なエスケープ文字として消費してはならない（SHALL NOT）。実 Backlog レンダラーが `\` をリテラル文字として扱う挙動に一致させ、`\` は `Node.Text` の一部として保持する。

#### Scenario: バックスラッシュ＋インライン記法
- **WHEN** Backlog テキスト `\''bold''` をパースする
- **THEN** 実 Backlog と同じく、`Node.Text("\")` と太字ノード `Bold("bold")` を生成する（`\` を消費しない）

#### Scenario: 行頭バックスラッシュ＋ブロックマーカー
- **WHEN** Backlog テキスト `\- item` をパースする
- **THEN** 行頭が `-` でないため箇条書きにならず、`Node.Text("\- item")` を含む段落を生成する

### Requirement: エスケープ除外領域
`CodeBlock`・`InlineCode` の中身、および URL（`Link.href`・`Image.src`）はエスケープしてはならない（SHALL NOT）。

#### Scenario: コードブロック内は素のまま
- **WHEN** `Node.CodeBlock` の中身に `*` や `|` や `` ` `` が含まれる
- **THEN** Markdown 出力でエスケープされず verbatim で出力される

#### Scenario: インラインコード内は素のまま
- **WHEN** `Node.InlineCode("a | b")` を Markdown で描画する
- **THEN** `|` はエスケープされない
