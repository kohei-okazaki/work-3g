# Dashboard 共通 UI

全画面で同じレイアウトと操作部品を使う。公開・認証済みの両状態を扱う[ログイン画面](src/main/resources/templates/login/index.html)と、3段階の[健康情報登録](src/main/resources/templates/healthinfo/input.html)が実装例。

## アイコン

共通入口で使用する Lucide アイコンを名前付きで import し、`data-lucide` にアイコン名を指定する。サイズは 20 px、色は親要素に合わせる。SVG は装飾として読み上げ対象から外し、操作名はボタンやリンクのテキストまたは `aria-label` で指定する。

## 画面を追加する手順

1. [ui.css](frontend/styles/ui.css) の `@source` が `templates/` 全体を走査する。共通部品は `templates/layout/ui/` に置き、条件分岐には完全なクラス名を書く。
2. [page.html](src/main/resources/templates/layout/ui/page.html) の `layout(title, body, actions)` に、タイトル・本文・ヘッダーの追加操作を渡す。追加操作がない場合は空フラグメント `~{}` を渡す。画面の本文にヘッダー・フッターや別の `main` を入れない。
3. レイアウトが `layout/assets :: ui` から CSS と [ui.ts](frontend/entries/ui.ts) を読む。個別の CSS、Bootstrap、画面幅別の HTML は追加しない。
4. [ビルドとブラウザー回帰テスト](README.md)で、入力エラー、履歴復帰、キーボードとタップ操作、画面幅変更、ページ全体の横スクロールの有無を確認する。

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

## 表示モード

- 共通ヘッダーの月ボタンでダークモードに、太陽ボタンでライトモードに切り替える。ボタン名は「ダークモード」で固定し、選択中は `aria-pressed="true"` にする。
- 初期表示はライト。[表示制御](frontend/components/theme.ts) が同じタブの `sessionStorage` から選択を復元する。保存が許可されない場合もその画面では切り替えられる。
- [共通配色](frontend/styles/ui.css) で背景、文字、枠線、フォーカス、グラフの色を定義する。カードや入力欄は `bg-panel`、主ボタンの文字は `text-on-brand` を使う。ダークモードの背景は `#0d1d21`、カードは `#172c30`、本文は `#edf7f6`、主ボタンは `#62dfc9`。
- [グラフの配色](frontend/components/charts/chart-theme.ts)は凡例と同じ CSS 変数から取得する。表示モードを切り替えたときは[描画済みのグラフ](frontend/components/health-chart.ts)の指標と系列の表示・非表示を保って再描画する。

## デザインルール

以下の色値はライトモードのもの。

| 対象 | 基準 |
| --- | --- |
| 色 | 背景は mist `#f0faf7`、カードは白、本文は ink `#163c41`、補足は muted `#49656b`。主要操作は brand `#00776c`、ホバー時は deep `#005c55`。 |
| 文字 | 日本語のシステムフォントを使用。本文・入力は16 px、ラベル・補足は14 px、画面見出しは24〜30 px。入力欄には常にラベルを付ける。 |
| 余白と幅 | 4 px 単位。左右余白は16 px、640 px 以上で32 px。通常のフォームは最大576 px、ログインは最大448 px、項目間20 px。ログインは1024 px から説明とフォームの2列。 |
| 角丸と影 | 入力・ボタン・通知は12 px、モーダルは16 px、カードは24 px。浮き上がる面にだけ `shadow-panel` を使う。 |
| 操作 | 主ボタンと入力欄は高さ48 px 以上。キーボードフォーカスは青 `#1064ce` の3 px 外枠と3 px の間隔で示す。 |
| エラー | フォーム全体の通知は上部に表示。項目エラーは danger `#ad253a` の枠と直下の説明で示し、`aria-invalid` と `aria-describedby` で関連付ける。 |
| 無効・送信中 | ネイティブの `disabled` と灰色の背景・文字を使う。送信中は状態を読み上げ、動きを減らす設定なら回転を止める。 |

### ログイン後のヘッダーと TOP

- [TOP](src/main/resources/templates/login/top.html) は `ui-wrap` で最大1152 px、`ui-cards` で間隔12〜20 px。既存の `ui-panel` に細い境界線と `shadow-card`、角丸18〜21 px を適用する。カード全体へのクリックやホバー効果は付けず、操作できるリンクとボタンだけを強調する。
- TOP の色は `ui-home` 内で brand `#007c70`、deep `#00695e`、本文 `#152f32`、補足 `#586e73`、境界 `#e2eae9`。背景は surface、見出しの下地は lake。グラフとバッジはテーマの weight・bmi・goal を共有する。増減は符号、矢印、色を組み合わせる。
- メイン見出しは24〜36 px。数値は等幅数字で28〜42 px、単位は14〜18 px。体重と差は小数第1位以上で有効桁を保持し、BMI・標準体重は要約だけ小数第1位に丸める。登録日時と全指標の値は「表で見る」から確認できる。
- `ui-icon` は44 px 四方、主要操作は高さ48 px 以上。色と影、ダイアログの不透明度は180 ms、グラフは指標変更時に不透明度を220 ms で切り替える。動きを減らす設定では即時に切り替える。
- 768 px 未満は体重と BMI を2列、目標体重を全幅にする。狭いカードでは装飾を省略し数値を優先する。1024 px 以上はグラフと最近の記録を約2対1に配置し、ヘッダーにホーム・記録一覧・目標設定を表示する。現在の機能はパンくずの URL に基づいて下線と `aria-current` で示す。小さい画面でもお知らせとメニューはヘッダーに残す。

## 画面幅と操作

- 320 px から1列を基本とする。375 px で一部の数値と選択肢、640 px で操作ボタンとメニューを2列にする。768 px で照会条件を横に並べ、1024 px でログインや TOP の表示を広げる。端末種別による分岐は行わない。
- 最初の Tab で「本文へ移動」を表示し、Enter で共通ヘッダーを飛ばす。入力は16 px 以上。主要操作は44 px 以上を確保する。サーバー検証後は最初の表示中のエラー入力欄に、項目を特定できない全体エラーでは通知にフォーカスする。
- メニューは全幅でボタンから開く。`aria-expanded` はダイアログの開閉と同期する。説明の表示中は背面の操作を抑止し、閉じるボタンはスクロール中も上端に残す。Escape は手前のダイアログを閉じ、起点へフォーカスを戻す。
- グラフは親領域に合わせて再描画する。TOP・照会の横軸は月日と時分の2行に短縮し、ツールチップと表には元の日時を残す。TOP は上部で1指標を選び、初期表示は体重。「表で見る」で全系列を開閉できる。期間分析では指標の選択欄と系列ボタンを使い、「日ごとの数値を表で確認」から欠測を除いた日次値を開く。照会では下部の凡例は色と記号で区別し、Enter・Space で系列を切り替える。非表示は取り消し線と `aria-pressed="false"` で示す。「グラフの数値を表で確認」から描画前でも全日時・全系列を確認できる。狭い画面では表の領域内だけ横スクロールできる。

## 入力とエラー表示

- 入力欄の左上にラベルを置き、右隣に「必須」「任意」を表示する。表示はラベルから分離し、読み上げる項目名を保つ。条件で必須になる欄は「条件付き必須」とし、条件を説明する。必須状態の変更だけを目的にブラウザーや Spring の制約を追加しない。
- 項目名と ID を揃え、`label[for]` を対応させる。`data-field`、`aria-invalid`、`aria-describedby` をテキスト・数値・日付・ファイル・セレクトボックス・ラジオボタンに付ける。ラジオボタンは同じグループの `name` でエラーを共有する。送信しない表示切替・装飾用のカレンダー・隠し項目は対象外。
- 単位はラベルに含めるか、入力欄内の右端に表示する。後者は `{id}-unit`、説明は `{id}-help` または共通の説明 ID、エラーは `{id}-error` とし、存在するものを順に `aria-describedby` へ列挙する。数値と単位が重ならない余白を確保する。
- [共通の入力処理](frontend/components/inputs.ts)がブラウザーの制約違反とサーバーからの項目エラーを同じ位置に示す。入力・選択時には修正した項目だけ表示を更新し、リセットで初期値と初期エラーを復元する。保存可否と項目間の相関はサーバーが判定する。
- 食事は表示順の `weight0`、`weight1` などで重量とエラーを照合する。運動の種目とセットは、複製直後に `initRepeatedFields` で一意の ID を割り当てる。JSON 作成に使う `name` は変えない。
- 全体エラーの通知は `role="alert" tabindex="-1"` とし、成功の通知にはフォーカスを移さない。[フォーカス処理](frontend/components/forms.ts)が非表示・無効な項目を飛ばし、操作できる不正欄がなければエラー通知に移る。

## 部品の使い方

[共通レイアウト](src/main/resources/templates/layout/ui/page.html) は `siteHeader`、`navigation`、`breadcrumbs`、`siteFooter` を組み込む。セッションの `seqUserId` がある場合に機能メニュー、設定、POST ログアウト、ホーム・お知らせへのリンクを表示する。メニュー内には一括登録と問い合わせを含む全機能を配置し、BMI・標準体重・基礎代謝量の説明を別のダイアログで開く。`breadcrumbList` は `viewName`・`url`・`current` を持つ要素を順番に渡す。現在位置はリンクにせず `aria-current="page"` を付ける。

[日付欄](frontend/components/dates.ts) は `input type="date"` に `id` と `name` を付け、外側の `label` から `for` で関連付ける。共通処理が `yyyy/MM/dd` の入力欄に切り替え、対応ブラウザーではカレンダーボタンを追加する。初期値・`min`・`max` と送信値は `yyyy-MM-dd` を使う。

[components.html](src/main/resources/templates/layout/ui/components.html) の部品は `th:replace="~{layout/ui/components :: 部品名(引数)}"` で呼び出す。

| 部品 | 渡すもの・使い方 |
| --- | --- |
| `heading(title, step)`・`completed(message)` | 登録、設定、問い合わせの見出しと入力・確認・完了の現在位置を示す。完了時は通知に続けて次の操作を置く。 |
| `actions(label)`・`confirm` | 送信とリセット、または確定と履歴で戻るボタンを並べる。回復確認の戻り先は専用の編集 URL を使う。 |
| `number(name, label, unit, example, validate)`・`errors` | 数値の単位、入力例、項目エラーをまとめる。最後の真偽値は肺活量計算の半角数字制約。全体エラーはフォーム上部に表示する。 |
| [一般利用者の入力部品](src/main/resources/templates/layout/ui/dashboard-user.html) | [登録・設定・回復](src/main/resources/templates/dashboard-user/) で使うメール候補、パスワード表示、プロフィール、出力フラグの入力欄。部品のプロパティ名はテンプレートで固定する。 |
| `paging` | お知らせと健康情報照会で共用。移動できない項目にはリンク先を設定しない。 |
| `weightChange(record)` | TOP で使う前回比。増減区分と符号付き差分、比較対象がない場合は「—」を表示する。 |
| `card(content)` | 見出しやフォームを含むフラグメントを渡す。 |
| `field(name, label, required, control)` | Spring の `th:object` 内で使用する。名前はテンプレート上で固定したプロパティ名とする。コントロールには `th:field` と `th:aria-invalid="${invalid}"` を指定する。 |
| `textField`・`textareaField`・`composition` | Spring の単行・複数行テキスト、体組成の数値を表示する。体組成の各欄は任意で、小数の桁数と単位は[健康情報入力](src/main/resources/templates/healthinfo/input.html)を参照。 |
| `inputField(id, label, required, messages, control)` | ラベル・必須区分・入力欄・エラーをまとめる。`required` は必須なら true、任意なら false、条件付きなら null。`messages` はエラー文字列かリストを渡し、エラーがなければ null。 |
| `dateField`・`selectField`・`memo`・`weight`・`workoutNumber` | [食事](src/main/resources/templates/meal/input.html)や[運動](src/main/resources/templates/workout/input.html)など、値を直接渡すフォームに使う。選択肢は画面側のフラグメントを渡す。`dateField` は通常、1001年1月1日以降の必須欄。任意のときは親要素に `th:with="optionalDate=true"`、下限のないときは `th:with="noMinimum=true"` を指定する。 |
| `fieldLabel`・`requirement`・`unit`・`error(id, messages)` | パスワードやラジオボタンなど、固有の操作がある欄では共通部分を組み合わせる。エラーは `th:text` で表示し、複数件は改行して並べる。 |
| `submit(id, label)`・`loading` | ID とボタン名を渡す。`method="dialog"` を除くフォームで、検証を通過した送信時に送信ボタンを無効化し、内蔵の送信表示があれば表示する。進捗はフォームの `data-progress-fields` に対象の name を空白区切りで指定し、`progress` に表示する。入力エラーは `data-field` と `error` で表示する。履歴復帰、または10秒後に解除する。サーバー側の多重送信防止は維持する。画面遷移には `a.ui-button.ui-secondary` を使う。 |
| `alert(message, error)` | 文字列とエラーかどうかの真偽値を渡す。本文は `th:text` でエスケープする。条件付き表示には外側の `th:block` に `th:if` を書く。 |
| `dataTable(caption, rows)` | 表題と `thead`・`tbody` 等の中身を渡す。見出しには `scope` を付ける。幅が足りないときは表内を横スクロールできる。 |
| `modal(id, title, content)` | ページ内で一意の ID、見出し、本文を渡す。フォームの外に配置し、開くボタンに `type="button" data-dialog="対象ID" x-on:click="openDialog" aria-haspopup="dialog"` を付ける。閉じるボタンまたは Escape で元の操作に戻る。 |

## daisyUI の採否

#1353 では **不採用**。ログイン画面の実装を [daisyUI のテーマ・部品設定](https://daisyui.com/docs/config/) と比較した。

- **実装効率**　ボタン・入力・カードの初期スタイルを短く指定できる。一方、既にカードと通知の構造は各1か所、入力欄の共通スタイルも1か所で管理している。ラベルや Spring の項目エラー、送信状態はどちらの方式でも画面側に必要になる。
- **デザインの自由度**　Tailwind のテーマだけで配色、余白、角丸、フォーカスを揃えられた。daisyUI でも変更可能だが、ブランド色、入力の高さ、フォーカス枠などをそのテーマや部品の既定値と照合する箇所が増える。
- **保守性**　ライト・ダークとも同じ部品を使い、共通の CSS 変数で配色を管理できる。
