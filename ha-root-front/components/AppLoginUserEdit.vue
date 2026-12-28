<template>
  <v-btn
    block
    variant="text"
    prepend-icon="mdi-account-cog-outline"
    :to="'/user/edit/' + $store.state.auth.seq_login_id"
  >
    管理者設定
  </v-btn>
</template>
