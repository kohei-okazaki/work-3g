<template>
  <AppList
    :list="list"
    title="API通信ログ一覧"
    icon="mdi-swap-horizontal"
    :headers="headers"
    :fields="fields"
    item-key="seq_api_log_id"
    detail-title="API通信ログ詳細"
    detail-label="API通信ログの詳細を表示"
    row-click
  >
    <template #[`item.api_name`]="{ item, open }">
      <button type="button" class="list-link list-truncate" @click.stop="open(item)">
        {{ item.api_name || "（API名なし）" }}
      </button>
    </template>
    <template #[`item.http_status`]="{ item }">
      <AppStatusBadge kind="http" :value="item.http_status" />
    </template>
    <template v-for="key in textColumns" :key="key" #[`item.${key}`]="{ item }">
      <span class="list-truncate">{{ item[key] || "—" }}</span>
    </template>
    <template #detail="{ item }">
      <dl class="detail-fields">
        <dt>API通信ログID</dt><dd>{{ item.seq_api_log_id }}</dd>
        <dt>API名</dt><dd>{{ item.api_name || "—" }}</dd>
        <dt>HTTPメソッド</dt><dd>{{ item.http_method || "—" }}</dd>
        <dt>HTTPステータス</dt>
        <dd><AppStatusBadge kind="http" :value="item.http_status" /></dd>
        <dt>URL</dt><dd>{{ item.url || "—" }}</dd>
        <dt>送信日時</dt><dd>{{ item.request_date || "—" }}</dd>
        <dt>受信日時</dt><dd>{{ item.response_date || "—" }}</dd>
        <dt>トランザクションID</dt><dd>{{ item.transaction_id || "—" }}</dd>
        <dt>要求本文（Body）</dt><dd>{{ item.body || "—" }}</dd>
        <dt>詳細</dt><dd>{{ item.detail || "—" }}</dd>
      </dl>
      <section v-if="item.transaction_id?.trim()">
        <h3 class="text-subtitle-1 font-weight-bold mt-6">同一トランザクションの通信</h3>
        <p class="text-caption text-on-surface-variant">このページ内の通信を送信日時順に表示</p>
        <ol class="transaction-timeline">
          <li v-for="entry in timeline(item)" :key="entry.seq_api_log_id">
            <div class="d-flex ga-2 align-center flex-wrap">
              <strong>#{{ entry.seq_api_log_id }} {{ entry.api_name || "（API名なし）" }}</strong>
              <AppStatusBadge kind="http" :value="entry.http_status" />
            </div>
            <div>送信 {{ entry.request_date || "—" }}</div>
            <div>受信 {{ entry.response_date || "—" }}</div>
          </li>
        </ol>
      </section>
    </template>
  </AppList>
</template>

<script setup>
import { computed } from "vue";
import { usePagedList } from "~/composables/usePagedList.js";

const list = usePagedList("apidata", "api_log_list", "API通信ログを取得できませんでした");
const textColumns = ["http_method", "transaction_id", "url", "body", "detail"];
const headers = [
  { title: "ログID", key: "seq_api_log_id", secondary: true },
  { title: "API名", key: "api_name" },
  { title: "HTTPメソッド", key: "http_method", secondary: true },
  { title: "HTTPステータス", key: "http_status" },
  { title: "送信日時", key: "request_date", secondary: true },
  { title: "受信日時", key: "response_date", secondary: true },
  { title: "トランザクションID", key: "transaction_id", secondary: true },
  { title: "URL", key: "url", secondary: true },
  { title: "Body", key: "body", secondary: true },
  { title: "通信詳細", key: "detail", secondary: true },
];
const statusText = row => String(row.http_status ?? "不明");
const fields = computed(() => [
  { key: "api_name", label: "API名" },
  { key: "transaction_id", label: "トランザクションID" },
  { key: "http_status", label: "HTTPステータス", read: statusText,
    options: [...new Set(list.items.map(statusText))].sort() },
]);

function timeline(item) {
  // 検索で隠れた行も含める。一覧の取得順は変更しない。
  return list.items
    .filter(row => row.transaction_id === item.transaction_id)
    .sort((a, b) => {
      // 固定長の yyyy/MM/dd HH:mm:ss。送受信とも未記録の行は末尾に置く。
      const left = a.request_date || a.response_date;
      const right = b.request_date || b.response_date;
      if (!left && right) return 1;
      if (left && !right) return -1;
      return (left || "").localeCompare(right || "") || a.seq_api_log_id - b.seq_api_log_id;
    });
}
</script>

<style scoped>
.transaction-timeline {
  margin: 16px 0 0 6px;
  padding-left: 16px;
  border-left: 2px solid rgb(var(--v-theme-border));
  list-style: none;
}
.transaction-timeline li {
  position: relative;
  margin-bottom: 16px;
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}
.transaction-timeline li::before {
  content: "";
  position: absolute;
  top: 7px;
  left: -22px;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: rgb(var(--v-theme-primary));
}
</style>
