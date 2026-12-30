<template>
  <div>
    <v-row align="center">
      <v-col sm="12">
        <v-card>
          <h2>ライブラリ一覧</h2>
          <v-card-text>
            <p class="mb-4">
              主要ライブラリの用途と利用先です。採用版は
              <a :href="source + 'ARCHITECTURE.md#技術スタック'">技術スタック</a>から取得しています。
            </p>
            <v-simple-table>
              <thead>
                <tr>
                  <th>#</th>
                  <th>名前</th>
                  <th>Version</th>
                  <th>内容</th>
                  <th>dashboard</th>
                  <th>api</th>
                  <th>batch</th>
                  <th>calc API</th>
                  <th>root api</th>
                  <th>root front</th>
                  <th>track api</th>
                  <th>docs</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(lib, i) in libraryList" :key="i">
                  <td>
                    <div>{{ i + 1 }}</div>
                  </td>
                  <td>
                    <div>{{ lib.name }}</div>
                  </td>
                  <td>
                    <div>{{ technologyVersions[lib.name] }}</div>
                  </td>
                  <td>
                    <div>{{ lib.description }}</div>
                  </td>
                  <td>
                    <v-icon v-if="lib.projects.includes('dashboard')" color="success">mdi-check</v-icon>
                    <div v-else></div>
                  </td>
                  <td>
                    <v-icon v-if="lib.projects.includes('api')" color="success">mdi-check</v-icon>
                    <div v-else></div>
                  </td>
                  <td>
                    <v-icon v-if="lib.projects.includes('batch')" color="success">mdi-check</v-icon>
                    <div v-else></div>
                  </td>
                  <td>
                    <v-icon v-if="lib.projects.includes('calc_api')" color="success">mdi-check</v-icon>
                    <div v-else></div>
                  </td>
                  <td>
                    <v-icon v-if="lib.projects.includes('root api')" color="success">mdi-check</v-icon>
                    <div v-else></div>
                  </td>
                  <td>
                    <v-icon v-if="lib.projects.includes('root front')" color="success">mdi-check</v-icon>
                    <div v-else></div>
                  </td>
                  <td>
                    <v-icon v-if="lib.projects.includes('track api')" color="success">mdi-check</v-icon>
                    <div v-else></div>
                  </td>
                  <td>
                    <v-icon v-if="lib.projects.includes('docs')" color="success">mdi-check</v-icon>
                    <div v-else></div>
                  </td>
                </tr>
              </tbody>
            </v-simple-table>
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>
  </div>
</template>
<script>
import { source } from "~/lib/navigation.mjs";

export default {
  setup() {
    return { source, technologyVersions: useAppConfig().technologyVersions };
  },
  data: function () {
    return {
      libraryList: [
        {
          name: "Spring Boot",
          description: "Javaアプリケーションのフレームワーク",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "Spring Security",
          description: "認証・認可を行うセキュリティフレームワーク",
          projects: ["dashboard", "api", "root api"],
        },
        {
          name: "Spring Batch",
          description: "バッチ処理フレームワーク",
          projects: ["batch"],
        },
        {
          name: "Spring Data Commons",
          description: "ページングなどのデータアクセス共通機能",
          projects: ["dashboard", "root api"],
        },
        {
          name: "AWS SDK for Java",
          description: "S3、SES、SQS、SSMなどのAWSサービスを利用するSDK",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "Jackson",
          description: "JSONのシリアライズ・デシリアライズ用ライブラリ",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "Apache POI",
          description: "Excel 帳票の生成と食品成分表の取り込み",
          projects: ["dashboard", "batch"],
        },
        {
          name: "Logback",
          description: "Javaアプリケーションのロギングライブラリ",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "MySQL Connector/J",
          description: "MySQLへ接続するJDBCドライバ",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "MyBatis",
          description: "SQLマッピングフレームワーク",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "MyBatis Spring",
          description: "MyBatisとSpringを連携するライブラリ",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "Flyway",
          description: "データベースマイグレーション用ライブラリ",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "Thymeleaf",
          description: "HTMLテンプレートエンジン",
          projects: ["dashboard"],
        },
        {
          name: "FreeMarker",
          description: "メール本文のテンプレートエンジン",
          projects: ["dashboard", "batch"],
        },
        {
          name: "HikariCP",
          description: "JDBCコネクションプール",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "Apache Commons Lang",
          description: "Java標準APIを補完するユーティリティライブラリ",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "OkHttp",
          description: "Slack APIなどへのHTTP通信用ライブラリ",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "Spring Security OAuth2 Resource Server / JOSE",
          description: "親 POM から継承する依存。管理 API の認証にはサーバーセッションを使用",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "JUnit",
          description: "Javaのテストフレームワーク",
          projects: ["dashboard", "api", "root api", "batch"],
        },
        {
          name: "AWS Lambda Runtime",
          description: "計算 Lambda は Python 標準ライブラリの json・math を使用",
          projects: ["calc_api"],
        },
        {
          name: "Django",
          description: "トラッキングAPIのWebフレームワーク",
          projects: ["track api"],
        },
        {
          name: "Django REST Framework",
          description: "DjangoでREST APIを構築するフレームワーク",
          projects: ["track api"],
        },
        {
          name: "boto3",
          description: "DynamoDBへ接続するAWS SDK for Python",
          projects: ["track api"],
        },
        {
          name: "Gunicorn",
          description: "トラッキングAPIのWSGI HTTPサーバ",
          projects: ["track api"],
        },
        {
          name: "Ruff",
          description: "PythonのLint・フォーマットツール",
          projects: ["calc_api", "track api"],
        },
        {
          name: "Vue",
          description: "フロントエンドUIフレームワーク",
          projects: ["root front", "docs"],
        },
        {
          name: "Nuxt",
          description: "Vueベースのアプリケーションフレームワーク",
          projects: ["root front", "docs"],
        },
        {
          name: "Vuetify",
          description: "Vue向けUIコンポーネントライブラリ",
          projects: ["root front", "docs"],
        },
        {
          name: "Material Design Icons",
          description: "画面表示用アイコンフォント（@mdi/font）",
          projects: ["root front", "docs"],
        },
        {
          name: "Axios",
          description: "HTTPクライアント",
          projects: ["root front"],
        },
        {
          name: "cross-env",
          description: "環境変数をOS非依存で設定する実行ツール",
          projects: ["root front"],
        },
        {
          name: "Sass",
          description: "CSSプリプロセッサ",
          projects: ["root front", "docs"],
        },
        {
          name: "TypeScript",
          description: "JavaScriptへ型を追加する開発言語・コンパイラ",
          projects: ["dashboard", "root front"],
        },
        {
          name: "vue-tsc",
          description: "Vue・TypeScriptの型チェックツール",
          projects: ["root front"],
        },
        {
          name: "vuetify-nuxt-module",
          description: "NuxtへVuetifyを統合するモジュール",
          projects: ["docs"],
        },
        {
          name: "Mermaid",
          description: "ドキュメント内の図を生成するライブラリ",
          projects: ["docs"],
        },
        {
          name: "PostCSS",
          description: "CSS変換ツール",
          projects: ["docs"],
        },
      ],
    };
  },
};
</script>
