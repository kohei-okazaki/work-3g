<template>
  <div>
    <AppMessageError v-if="error.hasError" :data="error" />
    <v-row justify="center" align="center">
      <v-col class="text-center" cols="12" sm="8" md="6">
        <br />
        <v-card>
          <v-card-title>{{ title }}</v-card-title>
          <v-card-text>
            <v-form ref="loginForm">
              <v-text-field
                v-model="seqLoginId"
                label="ログインID"
                autocomplete="username"
                prepend-icon="mdi-account-circle"
                :rules="[required]"
              ></v-text-field>
              <v-text-field
                v-model="password"
                label="パスワード"
                autocomplete="current-password"
                prepend-icon="mdi-lock"
                :append-icon="toggle.icon"
                :type="toggle.type"
                @click:append="show = !show"
                :rules="[required, passwordLength]"
              ></v-text-field>
            </v-form>
          </v-card-text>
          <v-card-actions>
            <v-btn
              color="primary"
              type="button"
              :disabled="loading"
              @click="submit"
            >
              <v-icon>mdi-account-arrow-right</v-icon>&ensp;ログイン
            </v-btn>
            <v-spacer />
            <v-btn color="primary" :to="`user/entry`">
              <v-icon>mdi-account-multiple-plus</v-icon>&ensp;管理ユーザ作成
            </v-btn>
          </v-card-actions>
        </v-card>
        <AppLoading :loading="loading" />
      </v-col>
    </v-row>
  </div>
</template>

<script setup>
definePageMeta({
  layout: "non-auth-layout",
  auth: false,
});
</script>

<script>
import { passwordLength } from "../../utils/password.mjs";

export default {
  // ログイン前のレイアウトを適用
  layout: "non-auth-layout",
  data: function () {
    return {
      title: "ログイン",
      seqLoginId: "",
      password: "",
      show: false,
      loading: false,
      required: (value) => !!value || "必ず入力してください",
      error: {
        hasError: false,
        message: null,
      },
    };
  },
  computed: {
    toggle: function () {
      const icon = this.show ? "mdi-eye" : "mdi-eye-off";
      const type = this.show ? "text" : "password";
      return {
        icon,
        type,
      };
    },
  },
  methods: {
    passwordLength,
    /**
     * ログイン処理
     */
    submit: async function () {
      this.loading = true;
      if (!(await this.$isValidForm(this.$refs.loginForm))) {
        // 入力値エラーの場合
        this.loading = false;
        return;
      }
      try {
        try {
          await this.$auth.loginWith("local", {
            data: { seq_login_id: this.seqLoginId, password: this.password },
          });
        } finally {
          this.password = "";
        }
        if (!(await this.$auth.refresh())) {
          throw new Error("ログイン状態を確認できませんでした。");
        }
        await this.$router.replace("/");
      } catch (error) {
        this.error.hasError = true;
        this.error.message = error?.message || "ログインできませんでした。";
      } finally {
        this.loading = false;
      }
    },
  },
};
</script>

<style scoped></style>
