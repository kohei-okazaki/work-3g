<template>
  <v-menu v-model="menu" location="bottom end" :offset="10" :close-on-content-click="false">
    <template #activator="{ props }">
      <v-btn v-bind="props" variant="text" class="admin-toggle" aria-label="管理者メニュー">
        <v-avatar color="primary-light" size="30">
          <v-icon icon="mdi-account-outline" size="20" color="primary" />
        </v-avatar>
        <span class="admin-id">ログインID {{ auth.seq_login_id }}</span>
        <v-icon icon="mdi-chevron-down" size="18" />
      </v-btn>
    </template>

    <v-card class="admin-menu" width="260">
      <div class="pa-4">
        <strong>ログインID {{ auth.seq_login_id }}</strong>
        <p class="mt-1 mb-0 text-medium-emphasis">権限　{{ roles || "なし" }}</p>
      </div>
      <v-divider />
      <div class="pa-2">
        <AppLoginUserEdit @click="menu = false" />
        <AppLogout />
      </div>
    </v-card>
  </v-menu>
</template>

<script setup>
import { computed, ref } from "vue";

const menu = ref(false);
const { $store } = useNuxtApp();
const auth = computed(() => $store.state.auth);
const roles = computed(() => auth.value.roles.map(({ label }) => label).join("、"));
</script>

<style scoped>
.admin-toggle {
  font-size: 13px;
  padding-inline: 6px;
}
.admin-id {
  margin-inline: 8px;
  max-width: 14ch;
  text-overflow: ellipsis;
  overflow: hidden;
}
.admin-menu {
  font-size: 14px;
  max-width: calc(100vw - 32px);
  overflow-wrap: anywhere;
}
.admin-menu :deep(.v-btn) {
  justify-content: start;
  min-height: 42px;
}
@media (max-width: 759px) {
  .admin-id { display: none; }
  .admin-toggle { min-width: 44px; padding-inline: 2px; }
}
</style>
