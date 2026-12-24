<template>
  <AppDocs :flow="flow" />
</template>

<script>
import AppDocs from "~/components/AppDocs.vue";

export default {
  components: {
    AppDocs,
  },
  data: function () {
    return {
      flow: [
        {
          id: "start",
          text: "メモ編集リクエスト受付",
          edgeType: "round",
          next: ["auth"],
        },
        {
          id: "auth",
          text: "JWTの署名・有効期限を検証",
          edgeType: "diamond",
          next: ["auth_error", "input"],
        },
        {
          id: "auth_error",
          text: "認証不可: 処理終了",
          edgeType: "round",
        },
        {
          id: "input",
          text: "認証成功: メモIDの型、件名・本文の必須と<br/>件名30文字以内を検証",
          edgeType: "diamond",
          next: ["invalid", "find"],
        },
        {
          id: "find",
          text: "ROOT_USER_NOTE_INFO検索<br/>ROOT_USER_NOTE_INFO.SEQ_ROOT_USER_NOTE_INFO_ID =<br/>パス.seq_root_user_note_info_id<br/>ROOT_USER_NOTE_INFO.SEQ_ROOT_LOGIN_INFO_ID・<br/>ROOT_USER_NOTE_INFO.DELETE_FLAG条件なし",
          edgeType: "diamond",
          next: ["missing", "update"],
        },
        {
          id: "missing",
          text: "対象なし: メモ未存在を返却<br/>HTTP 400・result: #quot;1#quot;",
          edgeType: "round",
        },
        {
          id: "update",
          text: "ROOT_USER_NOTE_INFO更新<br/>ROOT_USER_NOTE_INFO.SEQ_ROOT_USER_NOTE_INFO_ID =<br/>パス.seq_root_user_note_info_id<br/>ROOT_USER_NOTE_INFO.TITLE = ボディ.title<br/>取得済みROOT_USER_NOTE_INFO.S3_KEYへ本文をS3上書き",
          edgeType: "round",
          next: ["failure", "notice"],
        },
        {
          id: "notice",
          text: "編集後のメモをSlack添付で通知",
          edgeType: "round",
          next: ["failure", "success"],
        },
        {
          id: "success",
          text: "編集完了のJSONを返却<br/>HTTP 200・result: #quot;0#quot;",
          edgeType: "round",
        },
        {
          id: "invalid",
          text: "入力不正: Slackに例外通知<br/>HTTP 400・result: #quot;1#quot;",
          edgeType: "round",
        },
        {
          id: "failure",
          text: "DB・S3等の処理例外: Slackに通知<br/>HTTP 500・result: #quot;1#quot;",
          edgeType: "round",
        },
      ],
    };
  },
};
</script>
