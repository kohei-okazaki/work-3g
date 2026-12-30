<template>
  <div>
    <v-row align="center">
      <v-col sm="12">
        <v-alert type="info" variant="tonal" border="start">
          <div class="text-subtitle-1">概要</div>
          <div class="text-body-2">
            WSL2とDocker Composeでローカル開発環境を構築します。
            ローカルのMySQLイメージは <kbd>mysql:9.7.4.1-work3g.1</kbd> です。
            既存環境は先に <NuxtLink to="/docs/operations/migration/">開発環境の移行手順</NuxtLink> を確認してください。
            起動手順や既存DBを使う際の注意点は
            <a :href="defaultSource + 'ha-tools/docker/README.md'">ローカル開発手順</a>
            を参照してください。
          </div>
        </v-alert>
      </v-col>
    </v-row>

    <v-row align="center">
      <v-col sm="12">
        <v-expansion-panels multiple>

          <v-expansion-panel>
            <v-expansion-panel-header class="justify-self-start text-subtitle-1" disable-icon-rotate>
              <div>
                <v-icon color="primary">mdi-docker</v-icon>
                <span>Docker環境構築手順</span>
              </div>
            </v-expansion-panel-header>
            <v-expansion-panel-content class="text-body-2">
              <details>
                <summary>WSL2インストール手順</summary>
                <ol>
                  <li>タスクマネージャー → パフォーマンス → CPU に 「Virtualization: Enabled」</li>
                  <li>Windowsの設定からWSL2を有効にする。</li>
                  <li>PowerShellを管理者権限で起動し、以下のコマンドを実行する。<br>
                    <kbd>wsl --install -d Ubuntu</kbd>
                  </li>
                  <li>PCの再起動を行う。</li>
                  <li>以下のコマンドを実行する。<br>
                    <kbd>wsl --update</kbd><br>
                    <kbd>wsl -l -v</kbd>
                  </li>
                </ol>
              </details>
              <br>
              <details>
                <summary>Dockerインストール手順</summary>
                <ol>
                  <li><a href="https://docs.docker.com/get-docker/" target="_blank"
                      rel="noopener noreferrer">公式</a>よりDocker Desktop for Windowsをダウンロードする。</li>
                  <li>
                    Docker DesktopのWSL2バックエンドを有効にし、SettingsのResources → WSL Integrationで開発に使うディストリビューションを有効にする。
                  </li>
                  <li>
                    WSL2のシェルでDockerへの接続とComposeのバージョンを確認する。<br>
                    <kbd>docker info</kbd><br>
                    <kbd>docker compose version</kbd>
                  </li>
                </ol>
              </details>

            </v-expansion-panel-content>
          </v-expansion-panel>

          <v-expansion-panel>
            <v-expansion-panel-header class="justify-self-start text-subtitle-1" disable-icon-rotate>
              <div>
                <v-icon color="primary">mdi-language-java</v-icon>
                <span>Java環境構築手順</span>
              </div>
            </v-expansion-panel-header>
            <v-expansion-panel-content class="text-body-2">
              <details>
                <summary>Java インストール</summary>
                <p>
                  <a href="https://docs.aws.amazon.com/ja_jp/corretto/latest/corretto-25-ug/downloads-list.html"
                    target="_blank" rel="noopener noreferrer">Amazon Corretto 25</a> から OS に合う JDK をインストールします。
                </p>
                <p>
                  コマンドプロンプトまたはターミナルより以下のコマンドを実行する。
                </p>
                <kbd>java -version</kbd> と <kbd>javac -version</kbd> で JDK 25 を確認します。
                <p>JAVA_HOME は JDK のルートを指し、その bin を PATH の先頭に追加します。</p>
              </details>

              <br />

              <details>
                <summary>AWS CLI インストール手順（Windows）</summary>
                <p>
                  <a href="https://docs.aws.amazon.com/ja_jp/cli/latest/userguide/getting-started-install.html"
                    target="_blank" rel="noopener noreferrer">Windowsの場合</a>よりインストーラをダウンロードする。
                </p>
                <p>
                  ダウンロードした AWS CLI v2 のインストーラー
                  を実行し、「Next」ボタン押下
                </p>
                <v-img src="/wiki/win-cli-install1.png" alt="Windows Install手順1" title="Windows Install手順1" />
                <p>チェックボックスにチェックを付け、「Next」ボタン押下</p>
                <v-img src="/wiki/win-cli-install2.png" alt="Windows Install手順2" title="Windows Install手順2" />
                <p>「Next」ボタン押下</p>
                <v-img src="/wiki/win-cli-install3.png" alt="Windows Install手順3" title="Windows Install手順3" />
                <p>「Install」ボタン押下</p>
                <v-img src="/wiki/win-cli-install4.png" alt="Windows Install手順4" title="Windows Install手順4" />
                <p>「Finish」ボタン押下</p>
                <v-img src="/wiki/win-cli-install5.png" alt="Windows Install手順5" title="Windows Install手順5" />
                <br />
                <p>
                  上記インストールが正常に完了後、コマンドプロンプトより以下のコマンドを実行する。
                </p>
                <kbd>aws --version</kbd>
                <p>aws-cli/2. で始まることを確認します。</p>
              </details>

              <br />

              <details>
                <summary>AWS CLI インストール手順（Mac）</summary>
                <p>
                  <a href="https://docs.aws.amazon.com/ja_jp/cli/latest/userguide/getting-started-install.html"
                    target="_blank" rel="noopener noreferrer">Macの場合</a>よりインストーラをダウンロード
                </p>
                <p>
                  コマンドを叩くだけなので、<a href="https://awscli.amazonaws.com/AWSCLIV2.pkg" target="_blank"
                    rel="noopener noreferrer">ここ</a>から最新のAWS-CLI
                  インストーラファイル（AWSCLIV2.pkg）をダウンロード
                </p>
                <p>
                  ダウンロードした「AWSCLIV2.pkg」をダブルクリックし、インストール手順に従いインストール
                </p>
                <p>
                  インストール後、ターミナルで以下のコマンドを実行します。
                </p>
                <kbd>aws --version</kbd>
                <p>aws-cli/2. で始まることを確認します。</p>
              </details>

              <br />

              <details>
                <summary>AWS CLI ユーザを設定</summary>
                <p>次に以下のコマンドでローカル端末にAWSのIAMユーザを設定</p>
                <kbd>aws configure</kbd>
                <br /><br />
                <v-simple-table>
                  <thead>
                    <tr>
                      <th>項目名</th>
                      <th>設定値</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td>AWS Access Key ID</td>
                      <td>${事前に連携されたAWSアクセスキー}</td>
                    </tr>
                    <tr>
                      <td>AWS Secret Access Key</td>
                      <td>${事前に連携されたAWS秘密アクセスキー}</td>
                    </tr>
                    <tr>
                      <td>region name</td>
                      <td>ap-northeast-1</td>
                    </tr>
                    <tr>
                      <td>output format</td>
                      <td>json</td>
                    </tr>
                  </tbody>
                </v-simple-table>
                <v-alert type="error" variant="tonal" border="start">
                  上記設定を行わない場合、ローカルで呼び出すAWS-SDKの処理に失敗し一部機能が使えない
                </v-alert>
              </details>

              <br />

              <details>
                <summary>Java 設定</summary>
                <p>Eclipse は「Java → インストール済みの JRE」で JDK のルートを登録し、コンパイラーの準拠レベルを 25 に設定します。</p>
                <p>VS Code は「Java: Configure Java Runtime」で、作業先の OS の JDK を JavaSE-25 に割り当てます。</p>
              </details>

              <br />

              <details>
                <summary>Maven インストール</summary>
                <p>
                  <a :href="defaultSource + 'ha-pom/README.md#ビルド環境'">親 POM の手順</a>に従って
                  Maven 3.10.3 の bin を PATH に追加し、<kbd>mvn -v</kbd> で Maven と JDK の版を確認します。
                  検証スクリプトと Dashboard の E2E は PATH の mvn を使います。
                </p>
              </details>

            </v-expansion-panel-content>
          </v-expansion-panel>

          <v-expansion-panel>
            <v-expansion-panel-header class="justify-self-start text-subtitle-1" disable-icon-rotate>
              <div>
                <v-icon color="primary">mdi-language-python</v-icon>
                <span>Python構築手順</span>
              </div>
            </v-expansion-panel-header>
            <v-expansion-panel-content class="text-body-2">
              <details>
                <summary>Python インストール</summary>
                <p>
                  <a href="https://www.python.org/downloads/windows/" target="_blank"
                    rel="noopener noreferrer">Python 公式サイト</a>から Track 用の 3.14.11 と計算 API・ツール用の 3.15.3 を導入し、
                  <NuxtLink to="/docs/operations/migration/">モジュール別の仮想環境</NuxtLink>を作成します。
                  計算 API の Lambda は python3.15 を使用します。
                </p>
              </details>
            </v-expansion-panel-content>
          </v-expansion-panel>

          <v-expansion-panel>
            <v-expansion-panel-header class="justify-self-start text-subtitle-1" disable-icon-rotate>
              <div>
                <v-icon color="primary">mdi-nodejs</v-icon>
                <span>Node.js構築手順</span>
              </div>
            </v-expansion-panel-header>

            <v-expansion-panel-content class="text-body-2">
              <v-alert type="error" variant="tonal" border="start">
                <div class="text-body-2">
                  ドキュメントサイトの起動・静的生成にはWSL2上のNode.js と npm を使います。管理者画面のフロントは Compose で起動します。<br />
                  Dashboard と管理画面、HA Docs はそれぞれのロックから依存を導入します。
                </div>
              </v-alert>
              <details>
                <summary>Node.js インストール</summary>
                <p>
                  <a href="https://nodejs.org/ja/download/" target="_blank"
                    rel="noopener noreferrer">Node.js公式サイト</a>のLinux向け手順で、WSL2にNode.jsとnpmをインストールする。
                </p>
                <p>Node.js 26.15.1 を選択し、<kbd>npm install --global npm@12.2.3</kbd> で ha-docs/package.json の指定に揃える。</p>
                <p>
                  インストール後、WSL2でバージョンを確認する。
                </p>
                <kbd>node -v</kbd>
                <kbd>npm -v</kbd>
              </details>

              <br>
              <details>
                <summary>npm インストール</summary>
                <p>
                  WSL2で <kbd>ha-docs</kbd> に移動し、ロックファイルに従って依存関係をインストールする。
                </p>
                <kbd>npm ci</kbd>
                <p>
                  管理者画面フロントの依存関係はイメージのビルド時にインストールされる。
                </p>
              </details>

              <br />

              <details>
                <summary>npm モジュールの更新</summary>
                <v-alert type="error" variant="tonal" border="start">
                  <div class="text-body-2">
                    ライブラリの更新が発生した場合のみ、実施。基本不要
                  </div>
                </v-alert>
                <p>
                  WSL2で更新対象の <kbd>ha-docs</kbd> または <kbd>ha-root-front</kbd> に移動して実行する。
                </p>
                <kbd>npm update</kbd>
              </details>

              <br />

              <details>
                <summary>npm モジュールの追加</summary>
                <v-alert type="error" variant="tonal" border="start">
                  <div class="text-body-2">
                    ライブラリの更新が発生した場合のみ、実施。基本不要
                  </div>
                </v-alert>
                <p>
                  WSL2で追加対象の <kbd>ha-docs</kbd> または <kbd>ha-root-front</kbd> に移動して実行する。
                </p>
                <kbd>npm install --save ${module_name}</kbd>
              </details>

              <br />

              <details>
                <summary>Node.js の更新</summary>
                <p>
                  WSL2に導入したNode.jsを <kbd>ha-docs/package.json</kbd> の <kbd>engines.node</kbd> を満たすバージョンへ更新する。
                </p>
                <p>
                  以下のコマンドを実行し、更新したNodeのバージョンになっていればOK
                </p>
                <kbd>node -v</kbd>
              </details>
            </v-expansion-panel-content>
          </v-expansion-panel>

          <v-expansion-panel>
            <v-expansion-panel-header class="justify-self-start text-subtitle-1" disable-icon-rotate>
              <div>
                <v-icon color="primary">mdi-sitemap</v-icon>
                <span>IDE設定手順</span>
              </div>
            </v-expansion-panel-header>
            <v-expansion-panel-content class="text-body-2">
              <details>
                <summary>IDEダウンロード</summary>
                <p>
                  <a href="https://willbrains.jp/" target="_blank"
                    rel="noopener noreferrer">ここ</a>からJava 25 対応の JDT と m2e を含む Eclipse をダウンロード
                </p>
                <p>
                  任意のパスで上記のダウンロードしたzipを解凍
                </p>
              </details>

              <br />

              <details>
                <summary>アプリダウンロード</summary>
                <p>
                  Eclipse の git パースペクティブ
                  よりリモートリポジトリからクローン
                </p>
                <v-img style="width: 600px" src="/wiki/eclipse-config2.png" alt="IDE手順2" title="IDE手順2" />
                <br /><br />
                <v-img style="width: 500px" src="/wiki/eclipse-config3.png" alt="IDE手順3" title="IDE手順3" />
                <br /><br />
                <v-simple-table>
                  <thead>
                    <tr>
                      <th>項目名</th>
                      <th>設定値</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td>URI</td>
                      <td>{{ repository }}.git</td>
                    </tr>
                    <tr>
                      <td>ホスト</td>
                      <td>自動入力</td>
                    </tr>
                    <tr>
                      <td>リポジトリーパス</td>
                      <td>自動入力</td>
                    </tr>
                    <tr>
                      <td>ユーザー</td>
                      <td>自身のユーザ</td>
                    </tr>
                    <tr>
                      <td>パスワード</td>
                      <td>自身のユーザのパスワード</td>
                    </tr>
                  </tbody>
                </v-simple-table>
                <p>リポジトリをWSL2から参照できる場所に配置する。既定の <kbd>BASE_DIR</kbd> を使用する場合は、以下の場所にクローンする。</p>
                <kbd>C:\app\git</kbd>
              </details>

              <br />

              <details>
                <summary>プロジェクトインポート</summary>
                <p>
                  Eclipse の git パースペクティブ
                  よりGitリポジトリータブを選択。work3g配下のすべてのサブプロジェクトを選択。「プロジェクトのインポート」を押してimportする
                </p>
                <img src="/wiki/eclipse-config1.png" alt="IDE手順1" title="IDE手順1" />
              </details>

              <br />

              <details>
                <summary>開発用テンプレート設定</summary>
                <p>Eclipseより、以下の操作でテンプレートを設定する</p>
                <v-simple-table>
                  <thead>
                    <tr>
                      <th>#</th>
                      <th>操作</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td>1</td>
                      <td>
                        ウィンドゥ → 設定 → Java → コードスタイル →
                        クリーンアップ → インポート
                      </td>
                    </tr>
                    <tr>
                      <td>2</td>
                      <td>
                        以下のxmlをインポート<br /><kbd>/ha-tools/eclipse_tools/codecleanup.xml</kbd>
                      </td>
                    </tr>
                    <tr>
                      <td>3</td>
                      <td>
                        ウィンドゥ → 設定 → Java → コードスタイル →
                        コードテンプレート → インポート
                      </td>
                    </tr>
                    <tr>
                      <td>4</td>
                      <td>
                        以下のxmlをインポート<br /><kbd>/ha-tools/eclipse_tools/codetemplates.xml</kbd>
                      </td>
                    </tr>
                    <tr>
                      <td>5</td>
                      <td>
                        ウィンドゥ → 設定 → Java → コードスタイル →
                        フォーマッター → インポート
                      </td>
                    </tr>
                    <tr>
                      <td>6</td>
                      <td>
                        以下のxmlをインポート<br /><kbd>/ha-tools/eclipse_tools/codeformatter.xml</kbd>
                      </td>
                    </tr>
                  </tbody>
                </v-simple-table>
                <p>
                  次にファイル保存時に自動でテンプレートが適用されるように以下を設定
                </p>
                <v-simple-table>
                  <thead>
                    <tr>
                      <th>#</th>
                      <th>操作</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td>1</td>
                      <td>
                        ウィンドゥ → 設定 → Java → エディター → 保存アクション
                        を開く
                      </td>
                    </tr>
                    <tr>
                      <td>2</td>
                      <td>「保存時に選択したアクションを実行」にチェック</td>
                    </tr>
                    <tr>
                      <td>3</td>
                      <td>「ソース・コードのフォーマット」にチェック</td>
                    </tr>
                    <tr>
                      <td>4</td>
                      <td>すべての行をフォーマット を選択</td>
                    </tr>
                    <tr>
                      <td>5</td>
                      <td>「インポートの編成」にチェック</td>
                    </tr>
                    <tr>
                      <td>6</td>
                      <td>
                        「追加アクション」にチェック。お好みで好きな設定を追加して下さい
                      </td>
                    </tr>
                  </tbody>
                </v-simple-table>
              </details>
            </v-expansion-panel-content>
          </v-expansion-panel>

          <v-expansion-panel>
            <v-expansion-panel-header class="justify-self-start text-subtitle-1" disable-icon-rotate>
              <div>
                <v-icon color="primary">mdi-file</v-icon>
                <span>シェル関連設定手順</span>
              </div>
            </v-expansion-panel-header>

            <v-expansion-panel-content class="text-body-2">
              <details>
                <summary>Dockerシェルの設定</summary>
                <kbd>ha-tools/docker/const.txt</kbd> を開き、以下を修正する。
                <v-simple-table>
                  <thead>
                    <tr>
                      <th>項目名</th>
                      <th>設定値</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td>BASE_DIR</td>
                      <td>既定値と配置が異なる場合は、WSL2のリポジトリルートで実行した <kbd>pwd</kbd> の出力を設定する。</td>
                    </tr>
                  </tbody>
                </v-simple-table>
              </details>

              <br />

              <details>
                <summary>バッチ共通ファイルの修正</summary>
                <kbd>ha-batch/docker/const.txt</kbd> を開き、以下を修正する。
                <v-simple-table>
                  <thead>
                    <tr>
                      <th>項目名</th>
                      <th>設定値</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td>BASE_DIR</td>
                      <td>既定値と配置が異なる場合は、WSL2のリポジトリルートで実行した <kbd>pwd</kbd> の出力を設定する。</td>
                    </tr>
                  </tbody>
                </v-simple-table>
              </details>
            </v-expansion-panel-content>
          </v-expansion-panel>
        </v-expansion-panels>
      </v-col>
    </v-row>
  </div>
</template>

<script>
import { defaultSource, repository } from "~/lib/navigation.mjs";

export default {
  data: function () {
    return {
      defaultSource, repository,
    };
  },
};
</script>
