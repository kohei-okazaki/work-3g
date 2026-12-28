<template>
  <AppList
    :list="list"
    title="問い合わせ一覧"
    icon="mdi-message-text-outline"
    :headers="headers"
    :fields="fields"
    item-key="seq_inquiry_mng_id"
    detail-title="問い合わせ内容"
    detail-label="問い合わせの詳細を表示"
    :busy="updating !== null"
  >
    <template #feedback>
      <v-alert v-if="masterError" type="error" variant="tonal">
        {{ masterError }}
        <v-btn variant="text" @click="loadStatuses">再試行</v-btn>
      </v-alert>
      <v-alert v-if="updateError" type="error" variant="tonal">{{ updateError }}</v-alert>
      <v-progress-linear v-if="masterLoading" indeterminate aria-label="ステータス取得中" />
    </template>
    <template #[`item.type.label`]="{ item, open }">
      <button type="button" class="list-link list-truncate" @click="open(item)">
        {{ item.title || "（タイトルなし）" }}
      </button>
      <div class="list-truncate text-caption text-on-surface-variant">
        <span class="d-md-none">#{{ item.seq_inquiry_mng_id }} · </span>{{ item.type?.label || "不明" }}
      </div>
    </template>
    <template #[`item.status.value`]="{ item }">
      <div class="d-flex flex-column flex-sm-row align-center ga-1 ga-sm-2">
        <AppStatusBadge kind="inquiry" :value="item.status?.value" :label="item.status?.label" />
        <v-select
          v-if="list.canWrite && statuses.length"
          class="status-select"
          aria-label="ステータス変更"
          density="compact"
          hide-details
          :disabled="updating !== null || list.loading"
          :loading="updating === item.seq_inquiry_mng_id"
          :items="statuses"
          item-title="label"
          item-value="value"
          :model-value="item.status?.value"
          @update:model-value="changeStatus(item, $event)"
        >
          <template #selection>変更</template>
        </v-select>
      </div>
    </template>
    <template #[`item.responder_login_id`]="{ item }">{{ item.responder_login_id ?? "未割当" }}</template>
    <template #detail="{ item }">
      <dl class="detail-fields">
        <dt>管理ID</dt><dd>{{ item.seq_inquiry_mng_id }}</dd>
        <dt>タイトル</dt><dd>{{ item.title || "（タイトルなし）" }}</dd>
        <dt>問い合わせ種別</dt><dd>{{ item.type?.label || "不明" }}</dd>
        <dt>ステータス</dt>
        <dd><AppStatusBadge kind="inquiry" :value="item.status?.value" :label="item.status?.label" /></dd>
        <dt>問い合わせユーザID</dt><dd>{{ item.seq_user_id }}</dd>
        <dt>対応者ID</dt><dd>{{ item.responder_login_id ?? "未割当" }}</dd>
        <dt>登録日時</dt><dd>{{ item.reg_date || "—" }}</dd>
        <dt>更新日時</dt><dd>{{ item.update_date || "—" }}</dd>
        <dt>本文</dt><dd>{{ item.body }}</dd>
      </dl>
    </template>
  </AppList>
</template>

<script setup>
import { computed, ref } from "vue";
import { useInquiryNotice } from "~/composables/useInquiryNotice.js";
import { apiErrorMessage, usePagedList } from "~/composables/usePagedList.js";
import { mutationErrorMessage } from "~/composables/useRowEdit.js";

const { $axios, $store } = useNuxtApp();
const list = usePagedList("inquiry", "inquiry_list", "問い合わせを取得できませんでした");
const statuses = ref([]);
const masterLoading = ref(false);
const masterError = ref("");
const updateError = ref("");
const updating = ref(null);
const notice = useInquiryNotice();

const headers = [
  { title: "管理ID", key: "seq_inquiry_mng_id", width: 106, secondary: true },
  { title: "タイトル / 種別", key: "type.label" },
  { title: "ステータス", key: "status.value" },
  { title: "対応者ID", key: "responder_login_id", secondary: true },
  { title: "登録日時", key: "reg_date", secondary: true },
];
const fields = computed(() => [
  { key: "status", label: "ステータス", tabs: true, options: statuses.value, read: row => row.status?.value },
  { key: "seq_inquiry_mng_id", label: "管理ID" },
  { key: "title", label: "タイトル" },
  { key: "type", label: "問い合わせ種別", read: row => row.type?.label,
    options: [...new Set(list.items.map(row => row.type?.label).filter(Boolean))] },
]);

async function loadStatuses() {
  masterLoading.value = true;
  masterError.value = "";
  const fallback = "ステータスを取得できませんでした";
  try {
    const { data } = await $axios.get("inquiry/status");
    if (String(data.result) === "0" && data.statuses?.length) {
      statuses.value = data.statuses;
    } else {
      masterError.value = apiErrorMessage(data, fallback);
    }
  } catch (error) {
    masterError.value = apiErrorMessage(error.response?.data, fallback);
  } finally {
    masterLoading.value = false;
  }
}

async function changeStatus(item, status) {
  if (!list.canRead || !list.canWrite || updating.value !== null || list.loading || item.status?.value === status) return;
  const selected = statuses.value.find(option => option.value === status);
  if (!selected) return;

  updating.value = item.seq_inquiry_mng_id;
  updateError.value = "";
  list.success = "";
  const fallback = "ステータスを更新できませんでした";
  const responder = $store.state.auth.seq_login_id;
  try {
    const { data } = await $axios.put(`inquiry/${item.seq_inquiry_mng_id}`, {
      status, seq_login_id: responder,
    });
    if (String(data.result) === "0") {
      // 再取得に失敗しても、確定した状態とページ内の件数を一致させる。
      item.status = selected;
      item.responder_login_id = responder;
      list.success = "ステータスを更新しました。";
      if (notice.reader === responder) notice.afterUpdate();
    } else {
      updateError.value = apiErrorMessage(data, fallback);
    }
  } catch (error) {
    updateError.value = mutationErrorMessage(error, fallback);
  } finally {
    await list.load();
    updating.value = null;
  }
}

if (list.canRead) loadStatuses();
</script>

<style scoped>
.status-select { min-width: 88px; max-width: 98px; }
@media (max-width: 599px) {
  .status-select { width: 88px; }
}
</style>
