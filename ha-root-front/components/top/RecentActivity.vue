<template>
  <div class="panel-grid">
    <v-card
      v-for="group in groups"
      :key="group.field"
      class="recent-card"
      :aria-busy="recent.loading"
    >
      <header>
        <h3>{{ group.title }}</h3>
        <NuxtLink :to="group.to" :aria-label="pageFor(group.to).title + 'へ'">
          一覧へ<v-icon icon="mdi-chevron-right" size="18" />
        </NuxtLink>
      </header>
      <TopSectionStatus
        v-if="recent.loading || recent.failed"
        :loading="recent.loading"
        @retry="$emit('retry')"
      />
      <p v-else-if="!recent.data[group.field].length" class="empty">{{ group.empty }}</p>
      <ul v-else>
        <li v-for="(row, index) in recent.data[group.field]" :key="index">
          <template v-if="group.kind === 'inquiry'">
            <div>
              <b>{{ row.title || "（タイトルなし）" }}</b>
              <AppStatusBadge kind="inquiry" :value="row.status.value" :label="row.status.label" />
            </div>
            <small>管理ID {{ row.seq_inquiry_mng_id }}</small>
            <small>登録 {{ row.reg_date }}</small>
          </template>
          <template v-else-if="group.kind === 'job'">
            <div>
              <b>{{ row.job_name }}</b>
              <AppStatusBadge kind="job" :value="row.status" />
            </div>
            <small>開始 {{ row.start_time || "—" }}</small>
            <small>終了 {{ row.end_time || (running.includes(row.status) ? "実行中" : "—") }}</small>
          </template>
          <template v-else>
            <div>
              <b>{{ row.api_name }}</b>
              <AppStatusBadge kind="http" :value="row.http_status" />
            </div>
            <small>メソッド {{ row.http_method }}</small>
            <small>送信 {{ row.request_date }}</small>
          </template>
        </li>
      </ul>
    </v-card>
  </div>
</template>

<script setup>
import { pageFor } from "~/utils/navigation.js";

defineProps({ recent: { type: Object, required: true } });
defineEmits(["retry"]);

const running = ["STARTING", "STARTED", "STOPPING"];
const groups = [
  {
    kind: "inquiry", field: "inquiry_list", to: "/inquiry",
    title: "最新の問い合わせ", empty: "問い合わせはありません。",
  },
  {
    kind: "job", field: "job_list", to: "/job",
    title: "直近のバッチ実行結果", empty: "バッチ実行履歴はありません。",
  },
  {
    kind: "http", field: "api_error_list", to: "/apidata",
    title: "最新のAPIエラー", empty: "APIエラーはありません。",
  },
];
</script>

<style scoped>
.recent-card { align-self: stretch; }
header, li > div, a {
  display: flex;
  align-items: center;
}
header, li > div {
  justify-content: space-between;
  gap: 8px;
}
header { flex-wrap: wrap; padding: 14px 16px; }
h3 { margin: 0; font-size: 15px; }
a {
  color: rgb(var(--v-theme-primary));
  text-decoration: none;
  font-size: 13px;
  font-weight: 600;
}
a:hover { text-decoration: underline; }
ul { margin: 0; padding: 0; }
li {
  list-style: none;
  padding: 12px 16px;
  border-top: 1px solid rgb(var(--v-theme-border));
}
li > div { margin-bottom: 4px; }
small, .empty {
  display: block;
  font-size: 12px;
  color: rgb(var(--v-theme-on-surface-variant));
  font-variant-numeric: tabular-nums;
}
.empty { padding: 20px 16px; text-align: center; font-size: 14px; }
</style>
