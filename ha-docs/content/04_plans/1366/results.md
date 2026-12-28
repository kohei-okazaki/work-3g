# TOP 画面の変更前後

[Issue #1366](https://github.com/kohei-okazaki/work-3g/issues/1366) の対象はログイン後の [TOP](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md#32-top画面) と共通ナビゲーション。配色、余白、レスポンシブ表示の基準は [Dashboard 共通 UI](../../../../ha-dashboard/UI.md) を参照。

| Chromium の表示幅 | 変更前 | 変更後 |
| --- | --- | --- |
| PC 1440 px | [変更前の画面](screenshots/before-1440.png) | [変更後の画面](screenshots/after-1440.png) |
| スマートフォン 390 px | [変更前の画面](screenshots/before-390.png) | [変更後の画面](screenshots/after-390.png) |

## 見本との比較

- [デザインプレビュー](https://ha-dashboard-lakeside-2716.beamingbeacon64.chatgpt.site) から湖畔の WebP を使用し、目標カードの埋め込み SVG を `goal.svg` として配置した。見本の入力処理、記録、未読表示は取り込んでいない。
- [ブラウザー回帰テスト](../../../../ha-dashboard/e2e/dashboard.spec.ts) で架空アカウントを作成し、同じ10件を一括登録した直後に撮影した。見本は未登録状態で、比較画像は登録済み。登録時刻が同じでも各点を分けており、最新値は登録日時と ID の降順で決める。変更前は同時刻の最新値がグラフの末尾と異なる場合があった。
- 目標の編集は設定変更、「すべて見る」は健康情報照会に進む。BMI と標準体重の説明、フッターのバージョン表示や先頭へ戻る操作も利用できる。幅が狭い場合はカード内の装飾を省く。

## 確認対象

| 条件 | 確認方法 |
| --- | --- |
| 未登録、初回、前回比の増減・同値、目標達成 | [Controller テスト](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/login/controller/LoginControllerTest.java)、[専用 MySQL と MockMvc](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java)、ブラウザー回帰テスト |
| 6件目との比較、同じ秒の11件から最新10件を選択 | Controller テストと [11件のテストデータ](../../../../ha-dashboard/src/test/resources/fixtures/dashboard-top-history.sql) |
| 指標の切替、全指標の表、照会の複数系列、画面幅の変更 | ブラウザー回帰テスト。画像を再取得する手順は [README](../../../../ha-dashboard/README.md#ブラウザー回帰テスト) を参照 |
| 欠損値、同値、メーターの範囲外 | [フロントエンドテスト](../../../../ha-dashboard/frontend/build/health-chart.test.ts) と Controller テスト。標準体重は現行 DB で必須のため、欠損時の表示はテスト用のモデルで検証 |
