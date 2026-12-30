# 開発環境の移行手順（Windows 11・WSL2）

[#1439](https://github.com/kohei-okazaki/work-3g/issues/1439) の更新を取り込む開発者向けの手順です。2026年12月30日の [採用版と管理元](../../../../ARCHITECTURE.md#技術スタック) を基準にしています。各コマンドは指定した OS のリポジトリルートで実行してください。PowerShell と Bash は、作業する環境の手順を選びます。

**既存のデータを守るため、まずビルドと隔離テストまで進めます。** 開発・試験用 MySQL は [同梱物を修正したイメージ](../../../../Dockerfile.mysql) に切り替えます。通常の移行に DB 初期化、既存ボリュームの変更、AWS への反映、Terraform の state 移行は必要ありません。

## 変更点と作業範囲

| 対象 | 更新前 | 今回の変更と必要な作業 |
| --- | --- | --- |
| Java | 開発機の Corretto 25.0.2+10、Maven 3.9.11 | JDK 25.0.5.1+2、Maven 3.10.3 に切替。4アプリの Wrapper は 3.4.0 に統一 |
| Java アプリ | Boot 4.2.0、MyBatis 3.5.19、手動 Flyway 13.13.0 | 4.2.1、3.5.20、13.15.0 で再ビルド。実行時 Flyway は 12.11.0 を維持 |
| Track | Python 3.14.11、Gunicorn 26.2.0、boto3 1.43.114 | Python、Django 5.2.20、DRF 3.18.3 は維持。新しい venv で Gunicorn 27.0.1、boto3 1.45.10 を導入 |
| 計算 API・補助ツール | Lambda python3.14、ツール 3.15.0 | Lambda は python3.15。ローカルの計算・DB・API 試験にはそれぞれ Python 3.15.3 を使用 |
| Dashboard・管理・Docs | Node.js 24.15.0、npm 11.12.1（開発機） | 26.15.1、12.2.3 に切替。3つのロックから再導入し、Playwright 1.65.2 → 1.66.1 用ブラウザーを取得 |
| 画面と文書 | Vite 8.4.4、Vuetify 4.3.0、Mermaid 12.2.0 | 8.4.6、4.4.2、13.0.0 で再生成。Nuxt 4.7.1、Vue 3.5.48、Tailwind CSS 4.3.5 は維持 |
| 開発・試験 DB | mysql:9.7.4 | Compose と Testcontainers は `mysql:9.7.4.1-work3g.1`。dev の RDS は 9.7.4 のまま |
| IaC | Terraform 1.17.3、AWS Provider 6.75.0 | 両基盤とも据え置き。端末が旧版なら CLI を切り替えて再初期化 |

## 移行前の確認

- 作業中の変更を保存し、現在のコミット、ツールのパスと版、利用中のイメージ ID を手元に記録します。既存の JDK、仮想環境、イメージは確認が終わるまで残します。Compose のビルドは local タグを更新するので、戻す必要があるイメージには事前に別タグを付けます。
- Windows と WSL2 の両方でビルドする場合は作業ツリーを分けます。各 OS の venv、`node_modules`、Playwright のブラウザー、Maven の生成物を共有しません。Compose の Dashboard が同じツリーを使用中なら、別のツリーでビルドします。
- 既存の `.env`、DB のバックアップ・復元手順、AWS の接続設定と権限を確認します。認証情報や設定値をログに残さず、既存ファイルをサンプルで上書きしません。

### Windows 11（PowerShell）

```powershell
git status --short --branch
git rev-parse HEAD
wsl --list --verbose
Get-Command java,javac,mvn,node,npm,py -All
```

Ubuntu の VERSION が 2 であることを確認します。未導入なら [WSL の導入手順](https://learn.microsoft.com/en-us/windows/wsl/install) に従って管理者の PowerShell で `wsl --install -d Ubuntu` を実行し、再起動後に初期設定を済ませます。[Docker Desktop の WSL 2 エンジン](https://docs.docker.com/desktop/features/wsl/)と Ubuntu の WSL Integration を有効にします。

### Ubuntu（WSL2 の Bash）

```bash
git status --short --branch
git rev-parse HEAD
type -a java javac mvn node npm python3 terraform
docker info --format '{{.ServerVersion}}'
docker compose version
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml images
```

初回は未導入のコマンドがあっても構いません。既存の Compose 環境がない場合は最後の行を省略し、[ローカル開発手順](../../../../ha-tools/docker/README.md#wsl2での起動)で接続設定と両方の `BASE_DIR` を確認します。

## JDK と Maven

[Corretto 25](https://github.com/corretto/corretto-25/releases) の JDK と [Apache Maven](https://maven.apache.org/install.html) のバイナリーを OS と CPU に合わせて取得し、配布元のチェックサムを照合します。Windows は ZIP、WSL2 は Linux 用アーカイブを別々に展開します。次の例では展開先を `tools/jdk-25` と `tools/apache-maven-3.10.3` に揃えます。実際の配置に合わせて読み替えてください。

**PowerShell**

```powershell
$env:JAVA_HOME = "$HOME\tools\jdk-25"
$env:MAVEN_HOME = "$HOME\tools\apache-maven-3.10.3"
$env:Path = "$env:JAVA_HOME\bin;$env:MAVEN_HOME\bin;$env:Path"
java -version
javac -version
mvn -v
.\ha-api\mvnw.cmd -v
```

**WSL2 の Bash**

```bash
export JAVA_HOME="$HOME/tools/jdk-25"
export MAVEN_HOME="$HOME/tools/apache-maven-3.10.3"
export PATH="$JAVA_HOME/bin:$MAVEN_HOME/bin:$PATH"
java -version
javac -version
mvn -v
bash ha-api/mvnw -v
```

`JAVA_HOME` は JDK のルートです。`javac` が 25 系で、両方の Maven が 3.10.3 で、同じ JDK を参照していることを確認してください。Wrapper は初回に配布 ZIP を取得します。[検証スクリプト](../../../../ha-tools/scripts/verification/java.sh)と Dashboard の E2E は PATH の `mvn` を呼びます。確認後、必要なら Windows の環境変数と WSL2 のシェル設定に反映し、端末と IDE を開き直します。

### Eclipse と VS Code

- **Eclipse** は Java 25 対応の JDT と m2e を使用します。設定の [Java → Installed JREs](https://help.eclipse.org/latest/topic/org.eclipse.jdt.doc.user/reference/preferences/java/debug/ref-installed_jres.htm) で Standard VM に JDK のルートを追加し、JavaSE-25 と関連付けます。Java → Compiler の準拠レベルとプロジェクト固有の設定を 25 に揃えます。Maven → Installations で 3.10.3 のホームを選び、Maven → Update Project 後に実行構成の JRE も確認します。
- **VS Code** は作業先の Windows または WSL ウィンドウで [Java: Configure Java Runtime](https://code.visualstudio.com/docs/java/java-project#_configure-runtime-for-projects) を開きます。ユーザー設定またはリモート設定の `java.configuration.runtimes` で `JavaSE-25` の `path` にその OS の JDK ルートを設定します。Maven プロジェクトのコンパイル対象は [親 POM](../../../../ha-pom/pom.xml) の release に従います。プロジェクトを再読込し、統合端末でも `mvn -v` を確認します。

## Python の仮想環境

Windows は [Python の配布元](https://www.python.org/downloads/windows/) から 3.14.11 と 3.15.3 を共存させ、`py -3.14 -V` と `py -3.15 -V` で実版を確認します。WSL2 は [pyenv](https://github.com/pyenv/pyenv#installation) とビルドに必要なパッケージを準備します。OS のシステム Python は変更しません。

以下は新規の保存先を使う例です。同名の環境があれば別名にし、以後のコマンドでも同じパスを使います。DB ツールと API 試験は [ha-tools の個別手順](../../../../ha-tools/README.md) に沿って別々に作成します。

**PowerShell**

```powershell
py -3.14 -m venv target/venv-track
py -3.15 -m venv target/venv-calc
.\target\venv-track\Scripts\python.exe -m pip install -r ha_track/requirements.txt -r ha_track/requirements-dev.txt
.\target\venv-track\Scripts\python.exe -m pip check
.\target\venv-calc\Scripts\python.exe -m pip install -r ha-calc-api/requirements-dev.txt
.\target\venv-calc\Scripts\python.exe -m pip check
```

**WSL2 の Bash**

```bash
pyenv install -s 3.14.11
pyenv install -s 3.15.3
PYENV_VERSION=3.14.11 pyenv exec python -m venv target/venv-track
PYENV_VERSION=3.15.3 pyenv exec python -m venv target/venv-calc
target/venv-track/bin/python -m pip install -r ha_track/requirements.txt -r ha_track/requirements-dev.txt
target/venv-track/bin/python -m pip check
target/venv-calc/bin/python -m pip install -r ha-calc-api/requirements-dev.txt
target/venv-calc/bin/python -m pip check
```

各 venv の `python -V` で版を再確認します。計算 API の requirements は開発専用です。Lambda には標準ライブラリだけを使います。

## Node.js と画面資材

Windows は [Node.js 26.15.1](https://nodejs.org/en/download/archive/v26.15.1) の ZIP を展開し、WSL2 は Linux 版を選びます。例は Bash に [nvm](https://github.com/nvm-sh/nvm) を導入済みの場合です。Node 同梱 npm から指定版へ切り替え、依存の導入前に `node -v` が `v26.15.1`、`npm -v` が `12.2.3` と表示されることを確認します。

**PowerShell**

```powershell
$env:Path = "$HOME\tools\node-v26.15.1-win-x64;$env:Path"
npm install --global --prefix "$HOME\tools\npm-12" npm@12.2.3
$env:Path = "$HOME\tools\npm-12;$env:Path"
Get-Command node,npm -All
node -v
npm -v
npm --prefix ha-dashboard ci
npm --prefix ha-root-front ci
npm --prefix ha-docs ci
npm --prefix ha-dashboard run e2e:install
npm --prefix ha-root-front exec -- playwright install chromium
```

**WSL2 の Bash**

```bash
nvm install 26.15.1
nvm use 26.15.1
npm install --global npm@12.2.3
node -v
npm -v
npm --prefix ha-dashboard ci
npm --prefix ha-root-front ci
npm --prefix ha-docs ci
npm --prefix ha-dashboard run e2e:install
npm --prefix ha-root-front exec -- playwright install chromium
```

[npm ci](https://docs.npmjs.com/cli/v12/commands/npm-ci/) は各ディレクトリの `node_modules` を作り直します。事前に開発サーバーと watch を終了し、旧環境を残す場合は別の作業ツリーを使います。ロックと Dashboard の [.npmrc](../../../../ha-dashboard/.npmrc) を一緒に使います。[Playwright のブラウザー](https://playwright.dev/docs/browsers) は Dashboard の E2E に Chromium・Firefox・WebKit、管理画面に Chromium が必要です。両方を準備する場合は同じ版の Chromium の再取得を省けます。Linux の OS 依存は [Java CI](../../../../ha-infra/ci/buildspec-java-ci.yml) も参照してください。

## Docker の再ビルド

WSL2 の Bash で、リポジトリルートを基準に構成を検証してから7サービスをビルドします。接続設定が未準備なら先に [Compose の準備](../../../../ha-tools/docker/README.md#wsl2での起動) を済ませます。

```bash
compose=(docker compose --project-directory . -f ha-tools/docker/docker-compose.yml)
"${compose[@]}" config --quiet
"${compose[@]}" build --pull mysql ha-batch ha-api ha-dashboard ha-root-api ha-root-front ha-track
```

ここまでのコマンドではサービスを起動しません。Batch と Dashboard は開発用ステージです。[配布用の最終ステージと開発用ステージの検査](../../../verification.md#脆弱性検査)を区別してください。

MySQL は公式 9.7.4.1 から MySQL Shell を除き、OS パッケージと権限切替用の gosu を更新します。初回ビルドには Docker Hub、GitHub、Go モジュールと Oracle Linux の配布元への接続が必要です。mysql と mysqladmin は残ります。

専用 DB のテストだけなら、PowerShell または Bash で `docker build --pull -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .` を実行します。Maven・IDE・画面撮影と同じ Docker デーモンに作成してください。全件、Dashboard、管理 API の `java.sh` はこのイメージを自動で用意します。既存の公式タグは上書きしません。

`docker.sh build` は起動も行い、Java 起動時には Flyway が接続先に SQL を適用します。既存 DB に対する更新は別途、バックアップと復元確認、作業許可を得てから計画します。動作確認には専用のテスト DB を使用します。

## Terraform の再初期化

WSL2 に [Terraform 1.17.3](https://releases.hashicorp.com/terraform/1.17.3/) と [TFLint 0.66.0](https://github.com/terraform-linters/tflint/releases/tag/v0.66.0) の Linux 用バイナリーを用意し、旧版より先に PATH で見つかるようにします。次の Bash コマンドで両基盤を検証します。

```bash
terraform version
tflint --version
bash ha-tools/scripts/verification/terraform.sh --all
```

検証用コピーで毎回 `terraform init -backend=false -input=false` を行い、AWS Provider 6.75.0 の解決、fmt、validate、TFLint を確認します。既存の backend や state には接続しません。今回は制約に変更がなく、通常の移行に `-upgrade` は不要です。別途 Provider を更新するときは [制約とロックの確認](../../../../ha-infra/terraform/README.md#反映前のチェック) に従います。

## ビルドと動作確認

[品質検証手順](../../../verification.md) の準備を済ませ、WSL2 の Bash で対象ごとに実行します。各行の終了コードが 0 で、対象のテストが実行され、静的解析とカバレッジの基準を満たすことを確認します。Java の全件検証では Dashboard の依存導入、監査と Vite ビルドも行います。

```bash
v=ha-tools/scripts/verification
bash "$v/java.sh" --all
(source target/venv-track/bin/activate && bash "$v/python.sh" ha_track)
(source target/venv-calc/bin/activate && bash "$v/python.sh" ha-calc-api)
bash "$v/frontend.sh"
npm --prefix ha-root-front run build:local
npm --prefix ha-docs test
npm --prefix ha-docs run generate
node --test ha-docs/tests/static/output.test.mjs
```

- 環境の切替直後に全 POM を確認する場合は `mvn -B -ntp -f ha-pom/pom.xml -P local validate` を実行します。Java の成果物は各モジュールの `target/` に出力されます。単独の Maven コマンドは [親 POM のビルド環境](../../../../ha-pom/README.md#ビルド環境) を参照してください。
- 結合テストと E2E は別に実行します。[Dashboard](../../../../ha-dashboard/README.md#ブラウザー回帰テスト)・[管理 UI](../../../../ha-root-front/README.md#単体テスト)・[管理 API](../../../../ha-root-api/README.md#運用概要の結合テスト) の接続先とポートを確認してください。
- 依存、イメージ、IaC 変更時は [脆弱性検査](../../../verification.md#脆弱性検査) を追加します。Track と計算 API の監査もそれぞれの venv で実行します。標準検証の成功だけでは配布保留を解除できません。
- [静的配信の確認](../../../README.md#build-setup) でこの「開発環境の移行手順」を検索し、直接 URL を開いても本文が読めることを確認してください。

## AWS 側の手動確認

環境管理者が [CI/CD の外部設定](../../../../ha-infra/README.md) を照合します。AWS 上の操作は別途承認を得てから行います。

1. **CodeBuild** のプロジェクトごとに buildspec と選択イメージを確認します。Java CI は Corretto 25 と Wrapper 由来の Maven、画面のビルドは Node.js 26.15.1 と npm 12.2.3 を使います。Dashboard と管理 API のテストで Docker のビルドと起動、Dashboard のブラウザー用 OS 依存、Python CI の pyenv で両版を取得できること、キャッシュの切替、レポート権限を確認します。
2. **配布ジョブ** は AWS CLI v2、ECR 向けの Docker 特権モード、Trivy DB への通信を確認します。実行ログでツールの版、検査結果、成果物を確認します。未解決の重大な指摘がある間は配布を止めます。
3. **計算 API** は [既存スタックの更新引数](../../../../ha-calc-api/README.md#ランタイムとテスト) を確認します。更新時に `FunctionRuntime=python3.15` を明示し、更新後は3関数の実版と API Gateway 経由の応答を確認します。パッチは AWS 管理です。
4. **RDS** は東京リージョンでの提供状況と対象 DB の [9.7.4.R3](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/MySQL.Concepts.VersionMgmt.html) 適用状況を確認します。Community 用の 9.7.4.1 を Terraform のエンジン指定に転記しません。CloudShell の [接続手順](../../../../ha-infra/terraform/README.md) では、同じ CPU 向けに検査したイメージから mysql クライアントを起動します。

## エラー時の確認と復旧

| 症状 | 確認と対処 |
| --- | --- |
| release 25 を扱えない、Flyway Plugin が起動しない | `mvn -v` の Java home と Maven の版、IDE の実行構成を確認し、JDK と Maven の PATH を修正します。 |
| Java テストは成功しても JaCoCo の値が急落する | テスト中に IDE や他のビルドが `target/classes` を更新していないか確認し、出力先を分けて `bash ha-tools/scripts/verification/java.sh --all` を再実行します。 |
| Testcontainers が MySQL を取得できない | [Docker の再ビルド](#docker-の再ビルド) を参照し、テストと同じデーモンで `docker image inspect mysql:9.7.4.1-work3g.1 --format "{{.Id}}"` が成功することを確認します。 |
| pip が依存を解決できない | 対象 venv の `python -V` と `python -m pip -V` を確認し、正しい Python から別名の venv を作ります。 |
| EBADENGINE、npm ci の不一致、ネイティブモジュールの読込失敗 | PATH と npm の版、作業 OS を確認します。同じコミットの宣言・ロック・設定を揃えて再導入します。 |
| Playwright の実行ファイルが見つからない | テストと同じ OS・ユーザーで、対象パッケージのブラウザーを再取得します。 |
| Docker 内で libatomic.so.1 が見つからない | 更新後の Dockerfile で対象を再ビルドし、Node のコピー先で起動確認が通るか調べます。 |
| Terraform の制約またはプロバイダーの選択が不一致 | CLI の実パス、dev と modules の制約、Provider 配布元への接続を確認し、隔離検証をやり直します。 |

作業を中止する場合は、新しい端末で元の PATH と IDE 設定に戻し、保持した旧 venv を選択します。永続設定を変更した場合は記録した値に戻します。直前の検証済みコミットを別の作業ツリーに用意し、同じ時点の POM、ロック、Dockerfile、CI 設定で再構築します。旧イメージを使った切り分けは隔離環境に限定し、既存 DB を旧版で開いたり、脆弱性のある成果物を再配布したりしません。DB や AWS の変更後に問題が出た場合は書き込みを止め、環境管理者と承認済みの復旧手順を確認してください。
