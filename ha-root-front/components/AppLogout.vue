<template>
  <v-btn
    block
    prepend-icon="mdi-logout"
    variant="text"
    color="error"
    :loading="loading"
    :disabled="loading"
    @click="logout"
  >
    ログアウト
  </v-btn>
  <v-snackbar v-model="failed" role="alert">ログアウトを確認できません。再度お試しください。</v-snackbar>
</template>

<script>
export default {
  data: function () {
    return {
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
