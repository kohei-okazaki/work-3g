<template>
  <div class="overview">
    <header class="overview-heading">
      <AppTitle icon="mdi-view-dashboard-outline" title="運用概要" />
      <div v-if="notice.reader" class="refresh">
        <span role="status">
          <template v-if="lastUpdated">最終取得 {{ lastUpdated }}（日本時間）</template>
          <template v-else>{{ loading ? "取得中…" : "未取得" }}</template>
        </span>
        <v-btn color="primary" prepend-icon="mdi-refresh" :loading="loading" @click="refresh()">
          更新
        </v-btn>
      </div>
    </header>
    <v-alert v-if="!notice.reader" type="info" variant="tonal">照会権限がありません。</v-alert>
    <template v-else>
      <section aria-labelledby="metrics-title">
        <div class="section-heading">
          <h2 id="metrics-title">主要指標</h2>
          <span>各カードから通常の一覧へ移動できます</span>
        </div>
        <div class="panel-grid metrics">
          <v-card
            v-for="item in metrics"
            :key="item.to"
            class="metric-card"
            :aria-busy="item.state.loading"
          >
            <NuxtLink :to="item.to" :title="pageFor(item.to).title">
              <h3>{{ item.title }}</h3>
              <div v-if="!item.state.loading && !item.state.failed && item.count != null" class="value">
                <strong :class="item.color">{{ item.count.toLocaleString('ja-JP') }}</strong>
                {{ item.unit }}
              </div>
              <span class="metric-basis">
                <v-icon :icon="pageFor(item.to).icon" :class="item.color" size="18" />
                {{ item.basis }}
                <v-icon icon="mdi-chevron-right" size="18" class="ml-auto" />
              </span>
            </NuxtLink>
            <TopSectionStatus
              v-if="item.state.loading || item.state.failed"
              :loading="item.state.loading"
              @retry="item.retry"
            />
          </v-card>
        </div>
      </section>
      <section aria-labelledby="graphs-title">
        <div class="section-heading">
          <h2 id="graphs-title">日別推移</h2>
        </div>
        <div class="panel-grid">
          <TopMonthlyGraph
            v-for="graph in graphs"
            :key="graph.path"
            :graph="graph"
            @get-graph="loadGraph(graph, $event)"
          />
        </div>
      </section>
      <section aria-labelledby="recent-title">
        <div class="section-heading">
          <h2 id="recent-title">運用情報</h2>
          <span>各5件まで</span>
        </div>
        <TopRecentActivity :recent="recent" @retry="loadRecent" />
      </section>
    </template>
  </div>
</template>

<script setup>
import { computed } from "vue";
import { useOperations } from "~/composables/useOperations.js";
import { pageFor } from "~/utils/navigation.js";

const {
  summary, recent, graphs, notice, loading, lastUpdated,
  loadSummary, loadRecent, loadNotice, loadGraph, refresh,
} = useOperations();

const metrics = computed(() => {
  const counts = summary.data;
  return [
    { title: "一般利用者総数", basis: "現在・未削除", count: counts?.dashboard_user_count, to: "/account", unit: "人" },
    { title: "本日の健康情報登録数", basis: "登録日時", count: counts?.health_info_count, to: "/healthinfo" },
    { title: "未対応問い合わせ件数", basis: "全期間", count: notice.count, to: "/inquiry", alert: "warning" },
    { title: "本日のAPIエラー件数", basis: "要求送信日時", count: counts?.api_error_count, to: "/apidata", alert: "error" },
    { title: "本日のバッチ異常終了件数", basis: "終了日時", count: counts?.failed_job_count, to: "/job", alert: "error" },
  ].map(item => ({
    ...item,
    unit: item.unit ?? "件",
    color: item.count > 0 && item.alert ? `text-${item.alert}` : "text-primary",
    state: item.to === "/inquiry" ? notice : summary,
    retry: item.to === "/inquiry" ? loadNotice : loadSummary,
  }));
});
</script>

<style scoped>
.overview { container-type: inline-size; }
.overview-heading, .refresh, .section-heading, .metric-basis {
  display: flex;
  align-items: center;
  gap: 10px;
}
.overview-heading, .refresh, .section-heading {
  flex-wrap: wrap;
  font-size: 13px;
  color: rgb(var(--v-theme-on-surface-variant));
}
.overview-heading {
  justify-content: space-between;
  margin-bottom: 20px;
}
.refresh { margin-left: auto; justify-content: flex-end; }
.overview-heading h1, .section-heading h2 {
  margin: 0;
  color: rgb(var(--v-theme-on-background));
}
.section-heading { margin-bottom: 10px; row-gap: 2px; }
.section-heading h2 { font-size: 17px; }
section + section { margin-top: 24px; }
.panel-grid {
  display: grid;
  gap: 14px;
  grid-template-columns: minmax(0, 1fr);
  align-items: start;
}
.metrics { align-items: stretch; }
.metric-card {
  display: flex;
  flex-direction: column;
}
.metric-card a {
  flex: 1;
  padding: 14px;
  display: flex;
  flex-direction: column;
  text-decoration: none;
  color: inherit;
}
.metric-card a:focus-visible { outline-offset: -3px; }
.metric-card a:hover { background: rgb(var(--v-theme-primary-light)); }
.metric-card h3 { margin: 0; font-size: 13px; line-height: 1.45; }
.value {
  margin: auto 0;
  padding: 8px 0;
  font-size: 14px;
  font-weight: 600;
}
.value strong {
  font-size: 30px;
  line-height: 1.25;
  font-variant-numeric: tabular-nums;
}
.metric-basis {
  gap: 6px;
  font-size: 12px;
  color: rgb(var(--v-theme-on-surface-variant));
}
@media (min-width: 600px) {
  .panel-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .panel-grid :deep(> :last-child) { grid-column: 1 / -1; }
}
@media (min-width: 960px) {
  .metrics { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .metrics :deep(> :last-child) { grid-column: auto; }
  @container (min-width: 840px) {
    .panel-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
    .panel-grid :deep(> :last-child) { grid-column: auto; }
  }
}
@media (min-width: 1280px) {
  .metrics { grid-template-columns: repeat(5, minmax(0, 1fr)); }
}
@media (max-width: 599px) {
  .refresh { width: 100%; flex-wrap: nowrap; justify-content: space-between; font-size: 12px; }
  .metrics { gap: 8px; }
  .metric-card a {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-rows: auto auto;
    gap: 6px;
    align-items: center;
    padding-right: 36px;
  }
  .value { grid-area: 1 / 2 / 3; padding: 0; max-width: 140px; }
  .value strong { font-size: 24px; }
  .metric-basis :deep(.v-icon:last-child) {
    position: absolute;
    top: 50%;
    right: 10px;
    transform: translateY(-50%);
  }
}
</style>
