# 現行画面・資産台帳

対象リビジョンは `92cdda86baa2846b0e68133a442cbe7f94fb46b2`。[DashboardView](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/view/DashboardView.java) の26ビューを、[Controller](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/)、[templates](../../../../ha-dashboard/src/main/resources/templates/) の37ファイルと照合した。残る11件は画面に組み込む部品である。

## 画面と遷移

表のテンプレート名は `.html` を省略する。共通の3段階フローは、各行の URL 接頭辞の下で **GET input → POST confirm → POST complete**。確認で検証エラーなら入力を再表示する。確認画面の「戻る」はブラウザー履歴に戻る。確定は確認時のサーバー側状態を使う。

| 機能・テンプレート | 入口・遷移・画面内の状態 |
| --- | --- |
| ログイン `login/index` | 公開 GET /login。POST /login は認証フィルターへ。成功時の既定は /top、失敗は /login?error=true。作成ボタンから /accountregist/input、回復リンクから /accountrecovery/index。 |
| TOP `login/top` | 認証後 GET /top。最新・前回・目標、当日未登録時の入力導線、直近最大10件のチャート。ヘッダーから登録・一括・照会・設定・各計算、フッターから HOME / NEWS。POST /logout → /login?isLogout=true。 |
| アカウント作成 `accountregist/input, confirm, complete` | 公開 /accountregist の3段階。重複メールも入力へ戻る。完了 → GET /login。 |
| 回復 `accountrecovery/index, edit, confirm` | 公開 GET /accountrecovery/index → POST sendMail で同じ画面に受付結果。メールの GET edit/{id}?token=… → トークンなしの同パスにリダイレクト → POST confirm/{id}。戻るリンクは GET edit/{id}。POST complete/{id} 成功でセッションを終了し /login に完了表示。拒否時は共通エラー。 |
| 設定 `accountsetting/input, confirm, complete` | /accountsetting の3段階。本人の設定を初期表示、通常完了 → /top、削除確定時はセッション終了 → /login。 |
| 健康情報登録 `healthinfo/input, confirm, complete` | /healthinfo の3段階。完了 → /top、または GET /healthinfo/{csvdownload,exceldownload} で今回登録したデータを出力。 |
| CSV 一括登録 `healthinfofile/input, confirm, complete` | /healthinfofile の3段階。multipart で CSV を受け、確認・確定で保存ファイルを検証。完了 → /top。モバイルでは共通メニューの導線を非表示にする。 |
| 健康情報照会 `healthinforeference/index, detail` | GET /healthinforeference/index → GET /healthinforeference/refer。条件不正、0件、一覧・グラフ・ページングを同じ index に表示。詳細は GET detail?seqHealthInfoId=…、CSV / Excel は GET csvdownload / exceldownload。出力には本人の保存済み検索条件を使う。 |
| カロリー計算 `caloriecalc/index` | GET /caloriecalc/index → POST 同 URL。検証エラーまたは計算結果を同じ画面に表示。活動内容・計算方法の説明モーダル。 |
| 肺活量計算 `breathingcapacity/index` | GET /breathingcapacity/index → POST 同 URL。入力エラー・計算結果を同じ画面に表示。 |
| お知らせ `news/list` | GET /news/list。各見出しで本文を開閉。同じページに留まる。 |
| 問い合わせ `inquiry/input, confirm, complete` | /inquiry の3段階。エラー画面からも入力へ進める。完了 → /top。 |
| エラー `error/index` | DashboardExceptionHandler、回復拒否・/accountrecovery/denied から表示。問い合わせ、回復の再申請、ルート / へのリンクを持つ。/error の ViewController は別途 index.html を指定するため、直アクセスと例外描画を別々に検証する。 |

### 共通レイアウト・差し込み部品

全26画面が `layout/template :: layout(title,body,css)` に title・body の内容・link を渡す。レイアウトはセッションに応じてラッパーとナビゲーションを切り替え、モデルの breadcrumbList を描画する。以下は独立した URL を持たない。

| 所有元 | 使用するテンプレート |
| --- | --- |
| 全画面 | `layout/template` → `layout/header`・`layout/footer`。header → `layout/bmi-modal`・`layout/standardweight-modal`・`layout/basemetabolism-modal`。 |
| 照会 | `healthinforeference/result` が一覧、ページ、出力ボタン、グラフの canvas を持つ。 |
| 計算 | `breathingcapacity/result`、`caloriecalc/result` は結果表示部品。カロリー画面から `caloriecalc/lifework-metabolism-model`、結果から `caloriecalc/caloriecalcmethod-modal` を挿入。ファイル名の model は現物の綴り。 |

## 配布資産と依存

[共通テンプレート](../../../../ha-dashboard/src/main/resources/templates/layout/template.html) は全画面の head でローカル CSS 10本（298,245 bytes）、JS 11本（468,244 bytes）、外部 CSS 1本を参照する。ローカルの値はリポジトリ上の非圧縮転送前のファイル長。画面固有資産、HTML、CDN、画像は含まない。版は [static](../../../../ha-dashboard/src/main/resources/static/) 内のヘッダー・実装定数または CDN URL を根拠とする。

| 依存・配布版 | 現在の読込・用途 | 移行の担当 |
| --- | --- | --- |
| Bootstrap 4.4.1 / Popper.js 1.16.0 | CSS 本体と grid、JS 本体と Popper 同梱 bundle の両方を共通で読む。grid、navbar、card、form、table、alert、button は全体。共通・計算の modal と news の collapse は jQuery と data-toggle / data-dismiss に依存。reboot 単体と map も配置。 | #1353・#1354・#1355 |
| jQuery 3.4.1 | 全画面でプラグインより先に読み、ready / 選択 / イベント / 表示切替 / 動的 form に使用。mobile-menu.js は既に標準 DOM。 | #1355 |
| jQuery UI 1.12.1 / datepicker-ja | datepicker の JS、和訳、CSS と CSS 内画像。登録の生年月日、設定の生年月日、照会の開始・終了は既に type=date。旧初期化はコメント。和訳に独立版表記なし。 | #1356 |
| jQuery Validation Engine 3.1.1 / 日本語辞書 | JS、辞書（ヘッダーは ver2.0 用）、CSS。ログイン・作成・設定・単件・一括・照会・両計算・問い合わせのフォームで初期化。HTML の制約とプラグインのクラス、サーバー検証の項目差を確認する。 | #1356 |
| Mprogress 0.1.0 | JS と CSS は共通読込、初期化はログイン、作成、単件登録、両計算。入力済み項目数から更新。 | #1356 |
| Mailcheck 1.1.2 | 作成・設定・回復申請のみ追加読込。blur で候補ドメインを計算し、候補の選択で入力に反映。 | #1355。候補の振る舞いをテストし、TS から単独 API の npm 版を使うか同等の実装に置換 |
| Chart.js 2.8.0 | JS / CSS を全画面で読む。TOP・照会のみ inline で折れ線を初期化。体重・BMI・標準体重、日時ラベル、狭幅時の目盛り切替を保持。 | #1356、4系を対象画面だけでロード |
| Font Awesome 5.6.4 | 全画面の外部 CSS。HOME、NEWS、ユーザー、CSV、Excel は別のローカル PNG。アイコン移行時には CSS の疑似要素と画像の代替名も確認。 | #1356 → #1357 |

### 自作 CSS・JS とインライン処理

- CSS は layout（配置）、navigation（メニュー）、sort（一覧・pager）、最後に mobile（狭幅用上書き）。先頭3種は手配置の min 版を参照する。画像は static/image と jQuery UI の css/lib/images にある。
- common.js はタイトル押下 → GET /top、submit の一時無効化、スクロールに応じたページ先頭ボタンとアニメーション。head でのイベント登録は実際のフォームに結び付く時点も確認する。mobile-menu.js のタップ・外側クリック・aria-expanded・767.98px 境界を引き継ぐ。password.js はパスワードの表示切替、reference.js は日付欄の表示と GET フォームを生成する2種のダウンロードを担当する。
- inline script は11件。login/{index,top}、accountregist/input、accountsetting/input、accountrecovery/index、healthinfo/input、healthinfofile/input、healthinforeference/index、caloriecalc/index、breathingcapacity/index、inquiry/input にある。DOM 初期化、進捗、メール候補、画面遷移、グラフを画面単位に外出しする。
- inline イベントは6件。5つの確認画面の history.back() と設定入力のパスワード切替。style 属性は22件で、login/top、accountregist/input、accountrecovery/{index,edit,confirm} に集中する。style 要素は0件。
- 自作 JS とテンプレートに画面データ取得用の Ajax / fetch / XHR 呼出しは見当たらない。照会・ページング・ファイル取得は GET、更新と計算はフォーム POST。グラフはサーバーのモデルを th:inline で渡す。健康情報登録・計算等の外部 API 呼出しはサーバー側に残す。

## 維持する検証・セキュリティ境界

フォームの HTML 制約・入力補助、Bean Validation、BindingResult、照会の日付相関・一括ファイルの専用 Validator、登録時の業務検証を区別する。ログイン POST は認証フィルターが受けるため LoginForm の全注釈が働く前提にしない。確認時のセッションと MultiSubmitToken は CSRF と別の制御であり、UI のボタン制御だけでは代替できない。

[DashboardConfig](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/config/DashboardConfig.java) は回復専用チェーンを先に適用し、CSRF、拒否時の転送、no-referrer を設定する。通常チェーンの公開入口はログイン、登録、/error、/static/**。その他は認証が必要。Thymeleaf の POST フォームと POST ログアウトに CSRF を渡し、Principal・セッションの利用者と回復バージョンの検証、照会・詳細・出力の所有者制約を維持する。回復リンクの照合後はトークンを URL から除き、確定時もセッションの grant と確認 ID を照合する。

表示値は主に th:text / th:errors。生 HTML の th:utext は news/list の本文1箇所と caloriecalc/result の数値＋単位3箇所。前者の許容 HTML・配信側の処理は #1302 で決める。後者は値と静的な単位に分ける。グラフの値はデータとして渡し、外部スクリプトから文字列を HTML として挿入しない。CSP 適用は inline・CDN の解消と Report-Only の確認後。詳細は [Spring Security の CSRF リファレンス](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)。

## ビルドと既存テスト

| 入口 | 現状と後続の確認点 |
| --- | --- |
| [親 POM](../../../../ha-pom/pom.xml)・[dashboard POM](../../../../ha-dashboard/pom.xml) | Java 25 / Spring Boot 4.2.0。リソースを Maven でコピー、Boot が実行 JAR に再梱包。現行 finalName は `dashbaord-${project.version}`。static の URL は /static/**。dashboard に npm ビルドはない。 |
| [Dockerfile](../../../../Dockerfile.ha-dashboard)・[Compose](../../../../ha-build/docker/docker-compose.yml) | 配布用は Maven ビルド → JRE 25 に JAR コピー。ローカルは build ステージとソース bind mount、Maven install → spring-boot:run、8080。生成物の見え方を両入口で検証する。 |
| [Java CI](../../../../ha-infra/ci/buildspec-java-ci.yml)・[dashboard CD](../../../../ha-infra/cd/buildspec-ha-dashboard-cd-dev.yml) | CI は java.sh --ci。CD は Docker ビルド、成功時のみ ECR の :dev と image-uri.txt を発行。[配布スクリプト](../../../../ha-infra/cd/deploy-ha-dashboard-dev.sh) はタスク定義のイメージ参照を確認し ECS を再デプロイ、安定化を待つ。[CodeBuild の ECR サンプル](https://docs.aws.amazon.com/codebuild/latest/userguide/sample-docker.html) |
| [既存テスト](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/) | テストクラス17件と共通注釈 DashboardMySqlTest。Controller / フォーム / サービス、起動、認証・パスワード、CSRF、回復、例外表示、HealthInfoWebTest の所有者境界・検索・CSV/Excel・multipart をカバー。MockMvc とテスト専用 MySQL で HTTP / HTML を検証する。dashboard 専用のブラウザー E2E・JS テスト・性能ゲートは未整備。 |

### 仕様書との照合で残った点

[要件書 §16](../../01_requirements/01_dashboard/要件定義書.md) は TOP の0件時の専用案内、設定確認時の変更後メール表示、問い合わせの文字数案内とサーバー制約などの差を記録している。#1354 で表示改善と業務判断を分ける。回復権限が確認・確定に結び付かないという同節の記述は現行の UserRecoveryController / UserRecoveryWebTest と一致しない。回復の画面試験は現行の ID 照合・再検証を基準にし、要件書の履歴整理は仕様オーナーへ引き継ぐ。
