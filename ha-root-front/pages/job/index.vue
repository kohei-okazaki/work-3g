<template>
  <AppList
    :list="list"
    title="バッチ実行ログ一覧"
    icon="mdi-history"
    :headers="headers"
    :fields="fields"
    item-key="job_instance_id"
    detail-title="バッチ実行ログ詳細"
    detail-label="バッチ実行ログの詳細を表示"
  >
    <template #[`item.job_name`]="{ item, open }">
      <button type="button" class="list-link list-truncate" @click="open(item)">
        {{ item.job_name || "（ジョブ名なし）" }}
      </button>
    </template>
    <template #[`item.status`]="{ item }">
      <AppStatusBadge kind="job" :value="item.status" />
    </template>
    <template #[`item.parameter_list`]="{ item }">
      <div v-for="(parameter, index) in item.parameter_list?.slice(0, 2)" :key="index" class="d-flex ga-2">
        <span class="list-truncate">{{ parameter.name }}={{ parameter.value }}</span>
        <span v-if="index === 1 && item.parameter_list.length > 2" class="text-caption text-no-wrap">
          ほか{{ item.parameter_list.length - 2 }}件
        </span>
      </div>
    </template>
    <template #detail="{ item }">
      <dl class="detail-fields">
        <dt>ジョブインスタンスID</dt><dd>{{ item.job_instance_id }}</dd>
        <dt>ジョブ名</dt><dd>{{ item.job_name || "—" }}</dd>
        <dt>実行ステータス</dt>
        <dd><AppStatusBadge kind="job" :value="item.status" /></dd>
        <dt>開始日時</dt><dd>{{ item.start_time || "—" }}</dd>
        <dt>終了日時</dt><dd>{{ item.end_time || "—" }}</dd>
        <dt>起動パラメータ</dt>
        <dd>
          <div v-for="(parameter, index) in item.parameter_list" :key="index">
            {{ parameter.name }}={{ parameter.value }}
          </div>
        </dd>
      </dl>
    </template>
  </AppList>
</template>

<script setup>
import { computed } from "vue";
import { usePagedList } from "~/composables/usePagedList.js";

const list = usePagedList("job", "job_list", "バッチ実行ログを取得できませんでした");
const headers = [
  { title: "ジョブインスタンスID", key: "job_instance_id", secondary: true },
  { title: "ジョブ名", key: "job_name" },
  { title: "実行ステータス", key: "status" },
  { title: "開始日時", key: "start_time", secondary: true },
  { title: "終了日時", key: "end_time", secondary: true },
  { title: "起動パラメータ", key: "parameter_list", secondary: true, sortable: false },
];
const statusText = row => row.status || "不明";
const fields = computed(() => [
  { key: "job_name", label: "ジョブ名" },
  { key: "status", label: "実行ステータス", read: statusText,
    options: [...new Set(list.items.map(statusText))].sort() },
]);
</script>
