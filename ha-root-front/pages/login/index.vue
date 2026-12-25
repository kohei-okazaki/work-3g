<template>
  <div>
    <h1 class="auth-title">ログイン</h1>
    <AppMessageError v-if="error.hasError" :data="error" />
    <v-form @submit.prevent="submit">
      <v-text-field
        v-model="seqLoginId"
        label="ログインID"
        autocomplete="username"
        prepend-inner-icon="mdi-account-outline"
        :rules="[required]"
      />
      <AppPasswordField
        v-model="password"
        label="パスワード"
        autocomplete="current-password"
        :rules="[required, passwordLength]"
      />
      <v-btn
        type="submit"
        color="primary"
        size="large"
        block
        append-icon="mdi-arrow-right"
        :loading="loading"
        :disabled="loading"
      >
        ログイン
      </v-btn>
    </v-form>
    <div class="text-center mt-4">
      <NuxtLink class="register-link" to="/user/entry">
        <v-icon icon="mdi-account-plus-outline" size="18" />
        管理者登録
      </NuxtLink>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from "vue";
import { useRouter } from "#imports";
import { passwordLength } from "../../utils/password.mjs";

definePageMeta({ layout: "non-auth-layout", auth: false });

const { $auth } = useNuxtApp();
const router = useRouter();
const seqLoginId = ref("");
const password = ref("");
const loading = ref(false);
const error = reactive({ hasError: false, message: "" });
const required = (value) => !!value || "必ず入力してください";

async function submit(validation) {
  if (loading.value) return;
  loading.value = true;
  error.hasError = false;
  try {
    if (!(await validation).valid) return;
    try {
      await $auth.loginWith("local", {
        data: { seq_login_id: seqLoginId.value, password: password.value },
      });
    } finally {
      password.value = "";
    }
    if (!(await $auth.refresh())) {
      throw new Error("ログイン状態を確認できませんでした。");
    }
    await router.replace("/");
  } catch (cause) {
    error.hasError = true;
    error.message = cause.response?.status === 401
      ? "ログインIDまたはパスワードを確認してください。（401）"
      : cause.message || "ログインできませんでした。";
  } finally {
    loading.value = false;
  }
}
</script>

<style scoped>
.register-link {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  min-height: 36px;
  color: rgb(var(--v-theme-primary));
  text-decoration: none;
  font-weight: 600;
}
.register-link:hover { text-decoration: underline; }
</style>
