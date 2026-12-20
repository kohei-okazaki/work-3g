<template>
  <v-btn @click="logout" :loading="loading" variant="text">
    <v-icon>mdi-account-cancel</v-icon>
    <div>{{ message }}</div>
  </v-btn>
  <v-snackbar v-model="failed" role="alert">ログアウトを確認できません。再度お試しください。</v-snackbar>
</template>

<script>
export default {
  data: function () {
    return {
      message: "ログアウト",
      loading: false,
      failed: false,
    };
  },
  methods: {
    async logout() {
      if (this.loading) return;
      this.loading = true;
      this.failed = false;
      try {
        await this.$auth.logout();
      } catch {
        this.failed = true;
      } finally {
        this.loading = false;
      }
    },
  },
};
</script>

<style scoped></style>
