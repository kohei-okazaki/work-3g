# 移行前の画面と性能

2026-12-19 に `92cdda86baa2846b0e68133a442cbe7f94fb46b2` のテンプレートと静的資産で測定した。対象の37テンプレートと静的資産が、起動に使った target/classes のファイルと一致することを確認した。

## 比較画像

Chrome のビューポート先頭を撮影。PC は1280×900、モバイルは390×844、いずれも DPR 1。モバイルはタッチ対応のブラウザーエミュレーション。ログイン以外はテスト専用ユーザーの通常ログイン後に表示した。

| 画面 | 比較時にそろえる状態 | PC | モバイル |
| --- | --- | --- | --- |
| ログイン /login | 未認証、入力・メッセージなし | [PC](screenshots/login-pc.webp) | [モバイル](screenshots/login-mobile.webp) |
| TOP /top | 本人の有効記録4件、目標あり、当日未登録 | [PC](screenshots/top-pc.webp) | [モバイル](screenshots/top-mobile.webp) |
| 登録 /healthinfo/input | 身長・体重の入力前 | [PC](screenshots/input-pc.webp) | [モバイル](screenshots/input-mobile.webp) |
| 照会 /healthinforeference/refer | 2024-02-29 を直接指定、本人の有効記録2件、先頭ページ | [PC](screenshots/reference-pc.webp) | [モバイル](screenshots/reference-mobile.webp) |

## Lighthouse の実測値

各画面3回の中央値。CSS と JS は Lighthouse の network-requests で種別 Stylesheet / Script の transferSize を合計したバイト数。リクエスト数は同監査の全行数で、HTML・画像・外部 CSS 等も含む。LCP は秒、CLS は単位なし、スコアは100点満点。

| 画面 | CSS (B) | JS (B) | リクエスト | LCP (s) | CLS | Performance | Accessibility |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| ログイン | 313,690 | 472,572 | 24 | 5.506 | 0 | 66 | 93 |
| TOP | 313,690 | 472,572 | 27 | 5.650 | 0 | 65 | 100 |
| 登録 | 313,690 | 472,572 | 27 | 5.491 | 0 | 66 | 94 |
| 照会 | 313,690 | 473,629 | 31 | 5.636 | 0.000545 | 65 | 88 |

LCP 3回の範囲はログイン 5.501〜5.621秒、TOP 5.642〜5.683秒、登録 5.486〜5.494秒、照会 5.635〜5.641秒。全12回で Lighthouse の runtime error・run warning、HTTP 失敗はなかった。TOP の自動 Accessibility 100点もキーボード操作や読み上げの合否とは別に扱う。

## #1358 での再測定

1. Windows の localhost で Spring Boot 4.2.0 / Java 25 を起動する。今回使用したのは [DashboardMySqlTest](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/DashboardMySqlTest.java) の RANDOM_PORT と MySQL 9.7.4・Flyway。架空の有効ユーザー ID 42 をテスト DB に用意し、[dashboard-reference.sql](../../../../ha-dashboard/src/test/resources/fixtures/dashboard-reference.sql) を1回投入する。スケジューラーと Slack はテスト設定、メールアドレスの変換は [既存の認証結合テスト](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/login/auth/DashboardPasswordIntegrationTest.java) と同じテストダブルを使用。フォームログイン、パスワード照合、CSRF、本人のデータ検索はアプリを通す。
2. Chrome 159.0.8154.110 headless、Lighthouse 13.9.1、Node 24.15.0 を使用。ログインを未認証で測定し、その後に認証して残りの3画面を測定する。照会は `/healthinforeference/refer?healthInfoRegDateSelectFlag=1&fromHealthInfoRegDate=2024-02-29`。各画面の描画を一度済ませ、PC・モバイルの画像を撮り、同じサーバープロセスで続ける。
3. Lighthouse の navigation、performance と accessibility、mobile 412×823 / DPR 1.75、simulate（RTT 150 ms、1,638.4 Kbps、CPU 4倍）を使用。各回前に HTTP キャッシュをクリアし、ストレージリセットを無効にして認証セッションを維持する。外部 CSS も読み込む。各画面を3回測定し、最終 URL・HTTP 成功・画面固有のフォームまたはグラフを確認して中央値と変動幅を比較する。
4. 移行後も画像と指標を画面別に並べ、増減したリクエストを資産単位で特定する。WCAG 2.2 AA を目標とする手動確認、タブレット・実機の操作、帳票やモーダルの操作後の状態は #1358・#1359 で追加する。この測定はローカルの合成データによる比較で、本番利用者の速度目標を定めるものではない。
