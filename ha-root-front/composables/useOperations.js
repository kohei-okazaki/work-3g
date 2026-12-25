import { computed, reactive, ref, watch } from "vue";
import { useInquiryNotice } from "./useInquiryNotice.js";

const japanTime = new Intl.DateTimeFormat("ja-JP", {
  timeZone: "Asia/Tokyo", year: "numeric", month: "2-digit", day: "2-digit",
  hour: "2-digit", minute: "2-digit", second: "2-digit", hourCycle: "h23",
});
const now = () => japanTime.format(new Date());
const isCount = value => Number.isSafeInteger(value) && value >= 0;
const summaryKeys = ["dashboard_user_count", "health_info_count", "api_error_count", "failed_job_count"];
const recentKeys = ["inquiry_list", "job_list", "api_error_list"];

function section(read) {
  return reactive({ read, data: null, loading: false, failed: false, request: 0 });
}

function graph(path, field, title, basis, color, unit) {
  const state = section(data => {
    const rows = data[field];
    return Array.isArray(rows) && rows.every(row => isCount(row?.count) && typeof row.date === "string")
      ? rows : null;
  });
  return Object.assign(state, { path, title, basis, color, unit, month: "", today: "" });
}

export function useOperations() {
  const { $axios } = useNuxtApp();
  const notice = useInquiryNotice();
  const lastUpdated = ref("");
  const summary = section(data => summaryKeys.every(key => isCount(data[key])) ? data : null);
  const recent = section(data => recentKeys.every(key => Array.isArray(data[key])) ? data : null);
  const users = graph("dashboard_user", "user_reg_graph_list", "一般利用者登録数", "登録日", "primary", "人");
  const health = graph("healthinfo", "health_info_reg_graph_list", "健康情報登録数", "作成日", "success", "件");
  const api = graph("apidata", "api_log_graph_list", "API通信件数", "要求送信日", "secondary", "件");
  const graphs = [users, health, api];
  const sections = [summary, recent, ...graphs];
  const loading = computed(() => notice.loading || sections.some(item => item.loading));
  let sequence = 0;

  // 一括取得中に片方の月を切り替えても、もう片方の応答は有効。
  async function load(url, ...targets) {
    if (!notice.reader) return;
    const request = ++sequence;
    for (const target of targets) {
      Object.assign(target, { request, loading: true, failed: false, data: null });
    }
    let data;
    try {
      const response = await $axios.get(url);
      if (String(response.data?.result) === "0") data = response.data;
    } catch {
      // 失敗した領域だけを再試行可能にする。認証エラーの遷移は共通クライアントが扱う。
      data = null;
    }
    for (const target of targets) {
      if (request !== target.request) continue;
      target.data = data ? target.read(data) : null;
      target.failed = target.data === null;
      target.loading = false;
      if (!target.failed) lastUpdated.value = now();
    }
  }

  const loadSummary = () => load("top/summary", summary);
  const loadRecent = () => load("top/recent", recent);
  async function loadNotice() {
    if (await notice.load()) lastUpdated.value = now();
  }

  function loadGraph(target, month = target.month) {
    target.today = now().slice(0, 10);
    target.month = month;
    return load(`top/${target.path}?date=${month.replace("-", "")}`, target);
  }

  function refresh(initial = false) {
    const today = now().slice(0, 10);
    for (const target of graphs) {
      target.today = today;
      if (initial) target.month = today.slice(0, 7).replace("/", "-");
    }
    if (users.month === health.month) {
      load(initial ? "top" : `top?date=${users.month.replace("-", "")}`, users, health);
    } else {
      loadGraph(users);
      loadGraph(health);
    }
    loadGraph(api);
    loadSummary();
    loadRecent();
    loadNotice();
  }

  watch(() => notice.reader, (reader, _, onCleanup) => {
    if (!reader) return;
    refresh(true);
    onCleanup(() => {
      for (const target of sections) {
        Object.assign(target, { request: 0, data: null, loading: false, failed: false });
      }
      lastUpdated.value = "";
    });
  }, { immediate: true, flush: "sync" });

  return {
    summary, recent, graphs, notice, loading, lastUpdated,
    loadSummary, loadRecent, loadNotice, loadGraph, refresh,
  };
}
