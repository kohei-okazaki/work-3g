import { computed, onScopeDispose, reactive } from "vue";

export function apiErrorMessage(data, fallback) {
  return data?.errors?.[0]?.message || data?.error?.message || fallback;
}

export function usePagedList(resource, listKey, fallback) {
  const { $store, $axios } = useNuxtApp();
  const hasRole = (code) => $store.state.auth.roles.some(role => role.value === code);
  let sequence = 0;
  let requestedPage = 1;
  const list = reactive({
    canRead: computed(() => hasRole("01")),
    canWrite: computed(() => hasRole("02")),
    items: [],
    page: 1,
    totalPage: 0,
    loading: false,
    stale: false,
    error: "",
    success: "",
    dismissSuccess: () => { list.success = ""; },
    load,
    retry: () => load(requestedPage),
  });

  async function load(page = list.page) {
    if (!list.canRead) return;
    const request = ++sequence;
    requestedPage = page;
    list.loading = true;
    list.error = "";
    const separator = resource.includes("?") ? "&" : "?";
    try {
      const { data } = await $axios.get(`${resource}${separator}page=${page - 1}`);
      if (sequence !== request) return;
      if (String(data.result) !== "0" || !Array.isArray(data[listKey]) || !data.paging) {
        list.error = apiErrorMessage(data, fallback);
        return;
      }
      // 表示中の番号と行をまとめて切り替え、失敗時は直前のページを保つ。
      list.items = data[listKey];
      list.stale = false;
      list.page = Number(data.paging.current_page_num) + 1;
      list.totalPage = Number(data.paging.total_page);
    } catch (error) {
      if (sequence === request) {
        list.error = error.response?.status === 403
          ? "照会権限がありません。"
          : apiErrorMessage(error.response?.data, fallback);
      }
    } finally {
      if (sequence === request) list.loading = false;
    }
  }

  onScopeDispose(() => { sequence++; });
  load();
  return list;
}
