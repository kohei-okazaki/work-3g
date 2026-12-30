<template>
  <div>
    <v-row align="center">
      <v-col sm="12">
        <v-card>
          <h2>プロジェクト一覧</h2>
          <v-card-text>
            <v-simple-table>
              <thead>
                <tr>
                  <th>#</th>
                  <th>概要</th>
                  <th>詳細</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(project, i) in projects" :key="i">
                  <td>
                    <div>{{ i + 1 }}</div>
                  </td>
                  <td>
                    <div>{{ project.name }}</div>
                  </td>
                  <td>
                    <div>{{ project.description }}</div>
                  </td>
                </tr>
              </tbody>
            </v-simple-table>
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>

    <v-row align="center">
      <v-col sm="12">
        <v-card>
          <h2>Maven の直接依存と管理画面からの通信</h2>
          <v-card-text align="center">
            <Mermaid :code="dependencyDiagram" />
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>

    <v-row align="center">
      <v-col sm="12">
        <v-card>
          <h2>ローカル環境構成図</h2>
          <v-card-text align="center">
            <Mermaid :code="localDiagram" />
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>

    <v-row align="center">
      <v-col sm="12">
        <v-card>
          <h2>dev 環境構成図（設定上の構成）</h2>
          <v-card-text align="center">
            <Mermaid :code="devDiagram" />
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>

    <v-row align="center">
      <v-col sm="12">
        <v-card>
          <h2>健康情報登録フロー</h2>
          <v-card-text align="center">
            <v-img src="/wiki/health-info-regist-flow.png" alt="健康情報登録フロー" :aspect-ratio="1502 / 734" />
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>

    <v-row align="center">
      <v-col sm="12">
        <v-card>
          <h2>実行環境一覧</h2>
          <v-card-subtitle class="text-subtitle-2">ビルド・実行に使用する環境<br />FWやライブラリのバージョンについては<nuxt-link
              to="/wiki/libraries">ライブラリ一覧</nuxt-link>を参照</v-card-subtitle>
          <v-card-text>
            <v-simple-table>
              <thead>
                <tr>
                  <th>#</th>
                  <th>実行環境</th>
                  <th>バージョン</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(name, i) in runtimes" :key="name">
                  <td>
                    <div>{{ i + 1 }}</div>
                  </td>
                  <td>
                    <div>{{ name }}</div>
                  </td>
                  <td>
                    <div>{{ technologyVersions[name] }}</div>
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
import Mermaid from "~/components/Mermaid.vue";

export default {
  components: {
    Mermaid,
  },
  setup() {
    return { technologyVersions: useAppConfig().technologyVersions };
  },
  data: function () {
    return {
      dependencyDiagram: `graph TB
        front[ha-root-front] -. HTTP .-> root[ha-root-api]
        root & api[ha-api] & dashboard[ha-dashboard] & batch[ha-batch] --> business[ha-business] & db[ha-db] & common[ha-common]
        business --> db & common
        db --> common`,
      localDiagram: `graph LR
        browser[ブラウザー] --> front[ha-root-front :8083]
        browser -->|管理画面から HTTP| root[ha-root-api :8082]
        browser --> dashboard[ha-dashboard :8080]
        dashboard --> api[ha-api :8081]
        batch[ha-batch] --> api & root & track[ha-track :8086]
        root & api & dashboard & batch --> db[(MySQL)]`,
      devDiagram: `graph LR
        browser[ブラウザー] --> front[S3 / ha-root-front]
        browser -->|管理画面から HTTP| root[ECS / ha-root-api]
        browser --> dashboard[ECS / ha-dashboard]
        dashboard --> api[ECS / ha-api]
        batch[ECS / ha-batch] --> api & root & track[ECS / ha-track]
        track --> dynamo[(DynamoDB)]
        root & api & dashboard & batch --> db[(RDS MySQL)]`,
      projects: [
        {
          name: "ha-api",
          description: "アプリが提供するAPI機能を管理するmavenプロジェクト",
        },
        {
          name: "ha-batch",
          description: "アプリが提供するバッチ機能を管理するmavenプロジェクト",
        },
        {
          name: "ha-infra",
          description: "AWSのインフラ定義とCI/CDの設定を管理するプロジェクト",
        },
        {
          name: "ha-business",
          description: "業務ロジック機能を管理するmavenプロジェクト",
        },
        {
          name: "ha-common",
          description: "共通処理を管理するmavenプロジェクト",
        },
        {
          name: "ha-dashboard",
          description: "アプリが提供するダッシュボード画面機能をまとめたmavenプロジェクト(ユーザ向けシステム)",
        },
        {
          name: "ha-db",
          description: "データベースアクセスを管理するmavenプロジェクト",
        },
        {
          name: "ha-docs",
          description: "設計書・DB定義・AWSローカル検証資料とドキュメントサイトを管理するプロジェクト",
        },
        {
          name: "ha-calc-api",
          description:
            "Pythonの計算LambdaとAPI Gateway・CloudFormationを管理するプロジェクト",
        },
        {
          name: "ha-pom",
          description: "アプリのmavenプロジェクトで共通で読み込む親pomプロジェクト",
        },
        {
          name: "ha-root-api",
          description: "管理者用の Spring Boot API",
        },
        {
          name: "ha-root-front",
          description: "管理者用の Nuxt フロントエンド",
        },
        {
          name: "ha_track",
          description: "健康情報を蓄積するPythonプロジェクト（サービス名はha-track）",
        },
        {
          name: "ha-tools",
          description: "ローカルDocker環境・DB定義からのSQL生成・API自動テスト・開発補助ツールを管理するプロジェクト",
        },
      ],
      runtimes: ["Java", "Maven", "Node.js", "npm", "Python", "AWS Lambda Runtime"],
    };
  },
};
</script>
