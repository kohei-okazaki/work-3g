<template>
  <section class="admin-list">
    <div class="list-heading">
      <AppTitle :title="title" :icon="icon" />
      <slot name="actions" />
    </div>
    <v-sheet v-if="list.success" rounded class="d-flex align-center px-4 py-2 ga-2 text-success">
      <v-icon icon="mdi-check-circle-outline" />
      <span role="status">{{ list.success }}</span>
      <v-spacer />
      <v-btn icon="mdi-close" variant="text" size="small" aria-label="通知を閉じる" @click="list.dismissSuccess" />
    </v-sheet>
    <v-alert v-if="!list.canRead" type="warning" variant="tonal">
      この一覧を表示するには照会権限が必要です。
    </v-alert>
    <template v-else>
      <slot name="feedback" />
      <div v-if="list.error" class="d-flex align-center ga-2">
        <v-alert type="error" variant="tonal">
          {{ list.error }}
          <div v-if="list.stale">更新前の一覧です。再取得してから操作してください。</div>
        </v-alert>
        <v-btn variant="outlined" color="primary" prepend-icon="mdi-refresh" @click="list.retry">再試行</v-btn>
      </div>

      <v-card>
        <v-tabs v-if="tabs" v-model="filters[tabs.key]" color="primary" :aria-label="tabs.label">
          <v-tab value="">すべて</v-tab>
          <v-tab v-for="option in tabs.options" :key="option.value" :value="option.value">
            {{ option.label }}
          </v-tab>
        </v-tabs>
        <div class="list-search" role="search" aria-label="このページ内で検索">
          <div class="list-search-label">このページ内で検索</div>
          <div class="list-filters">
            <template v-for="field in inputs" :key="field.key">
              <v-select
                v-if="field.options"
                v-model="filters[field.key]"
                :items="field.options"
                :label="field.label"
                clearable
                hide-details
                density="compact"
              />
              <v-text-field
                v-else
                v-model="filters[field.key]"
                :label="field.label"
                autocomplete="off"
                prepend-inner-icon="mdi-magnify"
                clearable
                hide-details
                density="compact"
              />
            </template>
            <v-btn variant="text" prepend-icon="mdi-filter-remove-outline" @click="clear">クリア</v-btn>
          </div>
        </div>
        <v-data-table
          :headers="columns"
          :items="matches"
          :item-value="itemKey"
          :row-props="rowProps"
          :loading="list.loading"
          loading-text="読み込み中…"
          :items-per-page="-1"
          :mobile="false"
          hide-default-footer
          hover
        >
          <template v-for="name in cellSlots" :key="name" #[name]="scope">
            <slot :name="name" v-bind="scope" :open="open" />
          </template>
          <template #[`item.show_detail`]="{ item }">
            <v-btn
              icon="mdi-information-outline"
              variant="text"
              color="primary"
              size="40"
              :aria-label="detailLabel"
              :title="detailLabel"
              @click.stop="open(item)"
            />
          </template>
          <template #no-data>
            <div class="list-empty">
              <v-icon icon="mdi-text-search" size="26" />
              {{ filtering ? "検索条件に一致するデータはありません。" : "データはありません。" }}
            </div>
          </template>
        </v-data-table>
        <div class="list-footer">
          <span role="status">このページの表示件数　<strong>{{ matches.length }}</strong> / {{ list.items.length }} 件</span>
          <v-pagination
            v-if="list.totalPage > 1"
            :model-value="list.page"
            :length="list.totalPage"
            :total-visible="5"
            :disabled="busy"
            density="comfortable"
            active-color="primary"
            @update:model-value="list.load"
          />
        </div>
      </v-card>
      <AppDetailDrawer
        :open="!!selected"
        :title="detailTitle"
        :trigger="trigger"
        @close="selected = null"
      >
        <slot v-if="selected" name="detail" :item="selected" />
      </AppDetailDrawer>
    </template>
  </section>
</template>

<script setup>
import { computed, ref, shallowRef, useSlots, watch } from "vue";

const props = defineProps({
  list: Object, title: String, icon: String, headers: Array, fields: Array,
  itemKey: String, detailTitle: String, detailLabel: String, busy: Boolean, rowClick: Boolean,
});
const slots = useSlots();
const cellSlots = computed(() => Object.keys(slots).filter(name => name.startsWith("item.")));
const selected = shallowRef(null);
const trigger = shallowRef(null);
const filters = ref({});
const tabs = computed(() => props.fields.find(field => field.tabs));
const inputs = computed(() => props.fields.filter(field => !field.tabs));
function clear() {
  filters.value = tabs.value ? { [tabs.value.key]: "" } : {};
}
clear();

const active = computed(() => props.fields.filter(field =>
  String(filters.value[field.key] ?? "").trim() !== "",
));
const filtering = computed(() => active.value.length > 0);
const normalize = value => String(value ?? "").trim().toLowerCase();
const matches = computed(() => props.list.items.filter(item => active.value.every(field => {
  const value = field.read ? field.read(item) : item[field.key];
  const filter = filters.value[field.key];
  return field.options ? value === filter : normalize(value).includes(normalize(filter));
})));

const columns = computed(() => [
  ...props.headers.map(({ secondary, ...column }) => secondary
    ? { ...column, headerProps: { class: "list-secondary" }, cellProps: { class: "list-secondary" } }
    : column),
  { title: "詳細", key: "show_detail", sortable: false, width: 72, align: "center" },
]);

function open(item, opener = document.activeElement) {
  trigger.value = opener;
  selected.value = item;
}
function rowProps({ item }) {
  return {
    class: { "is-selected": selected.value === item, "pushable": props.rowClick },
    ...(props.rowClick && { onClick: event => {
      if (!event.target.closest("button, a")) open(item, event.currentTarget.querySelector("button"));
    } }),
  };
}
watch(() => props.list.items, () => { selected.value = null; });
</script>

<style>
.admin-list { display: grid; grid-template-columns: minmax(0, 1fr); gap: 16px; }
.list-heading, .list-footer, .list-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
}
.list-heading .page-title { margin: 0; }
.list-search { padding: 16px 20px 20px; }
.list-search-label {
  margin-bottom: 12px;
  font-size: 13px;
  font-weight: 600;
  color: rgb(var(--v-theme-on-surface-variant));
}
.list-filters .v-input { flex: 1 1 185px; min-width: 0; }
.admin-list .v-tabs + .list-search { border-top: 1px solid rgb(var(--v-theme-border)); }
.admin-list .v-data-table.v-table {
  border-inline: none;
  border-radius: 0;
  font-variant-numeric: tabular-nums;
  --v-table-row-height: 48px;
}
.admin-list .v-data-table .v-table__wrapper > table { min-width: 0; }
.admin-list .v-data-table .v-table__wrapper > table > thead > tr > th,
.admin-list .v-data-table tbody tr:hover {
  background-color: color-mix(in srgb, rgb(var(--v-theme-background)) 55%, rgb(var(--v-theme-surface)));
}
.admin-list .v-data-table thead th { font-size: 13px; }
.admin-list .v-data-table tbody td { padding-block: 4px; white-space: nowrap; }
.admin-list .v-data-table tbody tr.is-selected { background-color: rgb(var(--v-theme-primary-light)); }
.list-link {
  background: transparent;
  border: 0;
  padding: 0;
  cursor: pointer;
  font: inherit;
  text-align: left;
  color: rgb(var(--v-theme-primary));
  font-weight: 600;
}
.list-link:hover { text-decoration: underline; }
.list-truncate {
  display: block;
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.list-footer { padding: 12px 20px; color: rgb(var(--v-theme-on-surface-variant)); font-size: 13px; }
.list-footer strong { color: rgb(var(--v-theme-on-surface)); }
.admin-list .list-footer .v-pagination { margin: 0; max-width: 100%; }
.list-empty { display: grid; justify-items: center; gap: 8px; padding: 32px 0; color: rgb(var(--v-theme-on-surface-variant)); }
@media (max-width: 959px) {
  .admin-list .list-secondary { display: none; }
  .admin-list .v-data-table tbody td, .admin-list .v-data-table thead th { padding-inline: 8px; }
}
@media (max-width: 599px) {
  .admin-list .v-tabs .v-tab { flex: 1; min-width: 0; padding-inline: 6px; font-size: 13px; }
  .admin-list .v-tabs .v-slide-group__content { flex: 1; }
  .list-search, .list-footer { padding: 14px; }
  .list-filters .v-input { flex-basis: 100%; }
  .list-filters .v-input:last-of-type { flex-basis: 145px; }
  .list-footer { justify-content: center; }
  .list-truncate { max-width: min(42vw, 160px); }
  .admin-list .v-data-table tbody td, .admin-list .v-data-table thead th { padding-inline: 6px; }
  .list-heading .page-title { font-size: 20px; }
}
</style>
