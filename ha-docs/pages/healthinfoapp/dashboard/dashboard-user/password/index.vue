<template>
  <div>
    <v-row justify="center">
      <v-col sm="12">
        <AppBreadCrumbs :items="breadcrumbs" />
      </v-col>
    </v-row>
    <v-row justify="center">
      <v-col sm="12">
        <AppContentsTitle :title="breadcrumbs[breadcrumbs.length - 1].text" />
      </v-col>
    </v-row>
    <v-row justify="center">
      <v-col sm="12">
        <AppDocs :flow="flow" />
      </v-col>
    </v-row>
  </div>
</template>

<script setup>
definePageMeta({ path: "/healthinfoapp/dashboard/account/password" });
</script>

<script>
import AppBreadCrumbs from "~/components/AppBreadCrumbs.vue";
import AppContentsTitle from "~/components/AppContentsTitle.vue";
import AppDocs from "~/components/AppDocs.vue";

export default {
  // 健康管理Dashboardのレイアウトを適用
  layout: "healthinfoappDashboardLayout",
  components: {
    AppBreadCrumbs,
    AppContentsTitle,
    AppDocs,
  },
  data: function () {
    return {
      breadcrumbs: [
        {
          text: "Top",
          disabled: false,
          href: "/",
        },
        {
          text: "健康管理ダッシュボード",
          disabled: false,
          href: "/healthinfoapp/dashboard",
        },
        {
          text: "パスワード再設定",
          disabled: true,
          href: "/healthinfoapp/dashboard/account/password",
        },
      ],
      flow: [
        {
          id: "a0",
          text: "再設定メールの入力画面を表示",
          edgeType: "circle",
          next: ["a1"],
        },
        {
          id: "a1",
          text: "メールアドレスを入力して送信を押下",
          edgeType: "round",
          next: ["a2"],
        },
        {
          id: "a2",
          text: "メールアドレスの必須・長さ・形式を検証",
          edgeType: "diamond",
          next: ["a3", "a4"],
        },
        {
          id: "a3",
          text: "入力不正：同じ画面を返す",
          edgeType: "circle",
        },
        {
          id: "a4",
          text: "発行制限を確認し、許可時に<br/>USER_RECOVERY_MAIL_REQUESTへ登録",
          edgeType: "diamond",
          next: ["a5", "a6", "a9"],
        },
        {
          id: "a5",
          text: "登録の有無にかかわらず同じ受付結果を表示",
          edgeType: "circle",
        },
        {
          id: "a6",
          text: "非同期でDASHBOARD_USER_INFOを検索<br/>暗号化メールアドレスが一致し<br/>DELETE_FLAG = falseの行が1件か",
          edgeType: "diamond",
          next: ["a7", "a8"],
        },
        {
          id: "a7",
          text: "1件の場合はUSER_RECOVERY_TOKENに<br/>ダイジェストと回復世代を保存し、再設定URLを送信",
          edgeType: "circle",
        },
        {
          id: "a8",
          text: "0件または複数件の場合は送信しない",
          edgeType: "circle",
        },
        {
          id: "a9",
          text: "受付基盤の障害時は再試行を案内",
          edgeType: "circle",
        },
        {
          id: "b0",
          text: "メール内の再設定URLを開く",
          edgeType: "circle",
          next: ["b1"],
        },
        {
          id: "b1",
          text: "トークンの指定・ユーザIDの形式を確認",
          edgeType: "diamond",
          next: ["b2", "b3"],
        },
        {
          id: "b2",
          text: "未指定・形式不正・ユーザなし<br/>共通エラー画面",
          edgeType: "circle",
        },
        {
          id: "b3",
          text: "形式正常: USER_RECOVERY_TOKEN検索<br/>ユーザIDとトークンのダイジェストを照合",
          edgeType: "diamond",
          next: ["b2", "b4"],
        },
        {
          id: "b4",
          text: "DASHBOARD_USER_INFOの有効性と発行時の世代・アドレスを確認<br/>期限内かつ未消費のトークンだけを許可",
          edgeType: "diamond",
          next: ["b5", "b6"],
        },
        {
          id: "b5",
          text: "トークン不一致・期限切れ：共通エラー画面",
          edgeType: "circle",
        },
        {
          id: "b6",
          text: "有効：パスワード再設定入力画面を表示",
          edgeType: "circle",
        },
        {
          id: "c0",
          text: "新しいパスワードを入力して確認を押下",
          edgeType: "circle",
          next: ["c1"],
        },
        {
          id: "c1",
          text: "必須・形式・長さと<br/>確認用パスワードの一致を検証",
          edgeType: "diamond",
          next: ["c2", "c3"],
        },
        {
          id: "c2",
          text: "入力不正・不一致：入力画面を返す",
          edgeType: "circle",
        },
        {
          id: "c3",
          text: "入力正常: セッションの回復権限と<br/>DASHBOARD_USER_INFO・トークンの状態を再検証",
          edgeType: "diamond",
          next: ["c4", "c5"],
        },
        {
          id: "c4",
          text: "ユーザ不正：共通エラー画面",
          edgeType: "circle",
        },
        {
          id: "c5",
          text: "ユーザあり：確認画面を表示<br/>二重送信防止情報を発行",
          edgeType: "circle",
        },
        {
          id: "d0",
          text: "パスワード再設定確認画面",
          edgeType: "circle",
          next: ["d1", "d2"],
        },
        {
          id: "d1",
          text: "戻る：ブラウザ履歴で入力画面へ",
          edgeType: "circle",
        },
        {
          id: "d2",
          text: "確定：二重送信防止情報を確認",
          edgeType: "diamond",
          next: ["d3", "d4"],
        },
        {
          id: "d3",
          text: "手順不正・処理例外：共通エラー画面",
          edgeType: "circle",
        },
        {
          id: "d4",
          text: "保持あり: セッションの回復権限と<br/>DASHBOARD_USER_INFO・トークンの状態を再検証",
          edgeType: "diamond",
          next: ["d3", "d5"],
        },
        {
          id: "d5",
          text: "確認済みのパスワードハッシュを使用",
          edgeType: "round",
          next: ["d6", "d3"],
        },
        {
          id: "d6",
          text: "DASHBOARD_USER_INFOのパスワードと回復世代を更新<br/>同じトランザクションでトークンを消費",
          edgeType: "round",
          next: ["d7", "d3"],
        },
        {
          id: "d7",
          text: "二重送信防止情報を削除<br/>ログイン画面へ転送し完了メッセージを表示",
          edgeType: "circle",
        },
      ],
    };
  },
};
</script>

<style scoped></style>
