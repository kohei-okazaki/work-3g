# Dashboard 共通 UI

[ログイン画面](src/main/resources/templates/login/index.html) が最初の利用例。既存の URL、フォーム名、メッセージ、セッションの表示条件を引き継ぐ。[段階移行設計](../ha-docs/content/04_plans/1351/plan.md)の順に画面単位で切り替える。

## アイコン

各入口で使用する Lucide アイコンを名前付きで import し、`data-lucide` にアイコン名を指定する。サイズは 20 px、色は親要素に合わせる。SVG は装飾として読み上げ対象から外し、操作名はボタンやリンクのテキストまたは `aria-label` で指定する。

## 画面を移す手順

1. [ui.css](frontend/styles/ui.css) の `@source` に移行するテンプレートを追加する。パスはこの CSS からの相対指定。共通部品は `templates/layout/ui/` 配下に置く。ビルド時に検出できるよう `th:classappend` の分岐には完全なクラス名を書く。
2. [page.html](src/main/resources/templates/layout/ui/page.html) の `layout(title, body, actions)` に、タイトル・本文・ヘッダーの追加操作を渡す。追加操作がない場合は空フラグメント `~{}` を渡す。画面の本文にヘッダー・フッターや別の `main` を入れない。
3. 新レイアウトが `layout/assets :: ui` から CSS と [ui.ts](frontend/entries/ui.ts) を読む。Bootstrap CSS を必要とする画面は依存する操作を移し終えるまで `layout/template` と `common` のままにする。両入口を同じ画面に指定しない。
4. [ビルドとブラウザー回帰テスト](README.md)で、ログイン前後、入力エラー、戻る操作、キーボード操作を確認する。本番用ビルドでも CSS が当たり、未移行画面に Tailwind のベーススタイルが届かないことを確認する。

```html
<html lang="ja" xmlns:th="http://www.thymeleaf.org"
      th:replace="~{layout/ui/page :: layout(~{::title}, ~{::main/content()}, ~{})}">
<head><title>お知らせ</title></head>
<body>
  <main>
    <section th:replace="~{layout/ui/components :: card(~{::#notice})}">
      <h1 id="notice" class="text-2xl font-bold">お知らせ</h1>
    </section>
  </main>
</body>
</html>
```

## デザインルール

| 対象 | 基準 |
| --- | --- |
| 色 | 背景は mist `#f0faf7`、カードは白、本文は ink `#163c41`、補足は muted `#49656b`。主要操作は brand `#00776c`、ホバー時は deep `#005c55`。 |
| 文字 | 日本語のシステムフォントを使用。本文・入力は16 px、ラベル・補足は14 px、画面見出しは24〜30 px。入力欄には常にラベルを付ける。 |
| 余白と幅 | 4 px 単位。左右余白は16 px、640 px 以上で32 px。フォームは最大448 px、項目間20 px。ログインは1024 px から説明とフォームの2列。 |
| 角丸と影 | 入力・ボタン・通知は12 px、モーダルは16 px、カードは24 px。浮き上がる面にだけ `shadow-panel` を使う。 |
| 操作 | 主ボタンと入力欄は高さ48 px 以上。キーボードフォーカスは青 `#1064ce` の3 px 外枠と3 px の間隔で示す。 |
| エラー | フォーム全体の通知は上部に表示。項目エラーは danger `#ad253a` の枠と直下の説明で示し、`aria-invalid` と `aria-describedby` で関連付ける。 |
| 無効・送信中 | ネイティブの `disabled` と灰色の背景・文字を使う。送信中は状態を読み上げ、動きを減らす設定なら回転を止める。 |

## 部品の使い方

[共通レイアウト](src/main/resources/templates/layout/ui/page.html) は `siteHeader`、`navigation`、`breadcrumbs`、`siteFooter` を組み込む。セッションの `seqUserId` がある場合に機能メニュー、設定、POST ログアウト、ホーム・お知らせへのリンクを表示する。BMI・標準体重・基礎代謝量は旧モーダルの本文だけを再利用する。`breadcrumbList` は `viewName`・`url`・`current` を持つ要素を順番に渡す。現在位置はリンクにせず `aria-current="page"` を付ける。

[components.html](src/main/resources/templates/layout/ui/components.html) の部品は `th:replace="~{layout/ui/components :: 部品名(引数)}"` で呼び出す。

| 部品 | 渡すもの・使い方 |
| --- | --- |
| `card(content)` | 見出しやフォームを含むフラグメントを渡す。 |
| `field(name, label, control)`・`error(name, invalid)` | `th:object` の中で使用。名前はテンプレートに固定したフォームのプロパティ名、ラベルは表示名、入力欄は `th:field` 付きのフラグメント。入力欄に `class="ui-input"`、`data-field`、`th:aria-invalid="${invalid}"`、`aria-describedby="項目名-error"` を指定する。項目エラーは内部で `th:errors` から描画する。 |
| `submit(id, label)`・`loading` | ID とボタン名を渡す。`method="dialog"` を除くフォームで、検証を通過した送信時に送信ボタンを無効化し、内蔵の送信表示があれば表示する。進捗はフォームの `data-progress-fields` に対象の name を空白区切りで指定し、`progress` に表示する。入力エラーは `data-field` と `error` で表示する。履歴復帰、または10秒後に解除する。サーバー側の多重送信防止は維持する。画面遷移には `a.ui-button.ui-secondary` を使う。 |
| `alert(message, error)` | 文字列とエラーかどうかの真偽値を渡す。本文は `th:text` でエスケープする。条件付き表示には外側の `th:block` に `th:if` を書く。 |
| `dataTable(caption, rows)` | 表題と `thead`・`tbody` 等の中身を渡す。見出しには `scope` を付ける。幅が足りないときは表内を横スクロールできる。 |
| `modal(id, title, content)` | ページ内で一意の ID、見出し、本文を渡す。フォームの外に配置し、開くボタンに `type="button" data-dialog="対象ID" x-on:click="openDialog" aria-haspopup="dialog"` を付ける。閉じるボタンまたは Escape で元の操作に戻る。 |

## daisyUI の採否

#1353 では **不採用**。ログイン画面の実装を [daisyUI のテーマ・部品設定](https://daisyui.com/docs/config/) と比較した。

- **実装効率**　ボタン・入力・カードの初期スタイルを短く指定できる。一方、既にカードと通知の構造は各1か所、入力欄の共通スタイルも1か所で管理している。ラベルや Spring の項目エラー、送信状態はどちらの方式でも画面側に必要になる。
- **デザインの自由度**　Tailwind のテーマだけで配色、余白、角丸、フォーカスを揃えられた。daisyUI でも変更可能だが、ブランド色、入力の高さ、フォーカス枠などをそのテーマや部品の既定値と照合する箇所が増える。
- **保守性**　現状は単一テーマで、部品の選択やテーマ設定を追加で管理する利点が小さい。複数テーマや共通部品の種類が増えた段階で再評価する。
