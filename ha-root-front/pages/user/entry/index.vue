<template>
  <div>
    <h1 class="auth-title">管理者登録</h1>
    <AppMessageError v-if="error.hasError" :data="error" />
    <v-form v-if="api_data.api_result !== '0'" ref="entryForm" @submit.prevent="openUserEntryModal">
      <AppPasswordField
        v-model="password"
        label="パスワード"
        hint="15〜72文字。日本語、記号、空白も使えます。連番や漏えいした値は避けてください。"
        persistent-hint
        autocomplete="new-password"
        :rules="[required, newPassword]"
      />
      <AppPasswordField
        v-model="confPassword"
        class="mt-4"
        label="確認用パスワード"
        autocomplete="new-password"
        :rules="[required, newPassword]"
      />
      <v-btn block color="primary" size="large" type="submit" :disabled="loading">作成</v-btn>
      <v-btn block variant="text" class="mt-2" type="reset" :disabled="loading">リセット</v-btn>
    </v-form>
    <div v-else role="status">
      <p class="text-success font-weight-bold">管理者を登録しました。</p>
      <p class="my-3">以下のログインIDと、登録時に入力したパスワードでログインしてください。</p>
      <p class="bg-primary-light pa-3 text-center font-weight-bold rounded">
        ログインID = {{ api_data.seq_login_id }}
      </p>
      <v-btn block class="mt-5" color="primary" size="large" to="/login">ログイン</v-btn>
    </div>
    <ModalConfirmModal ref="confirm" />
    <AppLoading :loading="loading" />
  </div>
</template>

<script setup>
definePageMeta({
  layout: "non-auth-layout",
  auth: false,
});
</script>

<script>
import { newPassword } from "../../../utils/password.mjs";

const url = "user";

function getErrorMessage(data, fallback) {
  const messages = Array.isArray(data?.errors)
    ? data.errors.map((error) => error?.message).filter(Boolean).join("\n")
    : "";
  return messages || data?.error?.message || fallback;
}

export default {
  data: function () {
    return {
      error: {
        hasError: false,
        message: null,
      },
      password: "",
      confPassword: "",
      required: (value) => !!value || "必ず入力してください",
      loading: false,
      api_data: {
        api_result: "",
        seq_login_id: "",
      },
    };
  },
  methods: {
    newPassword,
    async openUserEntryModal(event) {
      if (this.loading || !(await event).valid) {
        return;
      }

      if (
        await this.$refs.confirm.open("ユーザ作成", "管理者を登録しますか？", {
          width: 400,
        })
      ) {
        if (!(await this.$isValidForm(this.$refs.entryForm))) {
          // 入力値エラーの場合
          return;
        }
        this.entryUser();
      }
    },
    entryUser: async function () {
      this.loading = true;
      this.error.hasError = false;
      this.error.message = null;
      let reqBody = {
        password: this.password,
        conf_password: this.confPassword,
      };
      try {
        const result = await this.$axios.post(url, reqBody);
        if (result?.data?.result === "0") {
          // ユーザ作成APIが正常終了した場合
          this.api_data.api_result = result.data.result;
          this.api_data.seq_login_id = result.data.seq_login_id;
        } else {
          this.error.hasError = true;
          this.error.message = getErrorMessage(
            result?.data,
            "ユーザ作成に失敗しました。",
          );
        }
      } catch (error) {
        this.error.hasError = true;
        this.error.message = getErrorMessage(
          error?.response?.data,
          error?.message || "ユーザ作成に失敗しました。",
        );
      } finally {
        this.password = "";
        this.confPassword = "";
        this.loading = false;
      }
    },
  },
};
</script>
