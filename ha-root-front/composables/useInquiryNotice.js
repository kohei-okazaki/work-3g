import { computed, reactive, watch } from "vue";

// セッションと同じ Nuxt アプリ内でだけ共有する。通信中の Promise は永続化しない。
export function createInquiryNotice(store, apiClient) {
  const reader = computed(() => {
    const { roles, seq_login_id: loginId } = store.state.auth;
    return roles.some(role => role.value === "01") ? loginId : "";
  });
  const initial = () => ({ count: null, loading: false, failed: false });
  const notice = reactive({ ...initial(), reader, load, afterUpdate });
  let pending;

  watch(reader, () => {
    pending = undefined;
    Object.assign(notice, initial());
  }, { flush: "sync" });

  function load() {
    if (!reader.value) return Promise.resolve(false);
    if (pending) return pending;
    notice.loading = true;
    notice.failed = false;
    const request = apiClient.get("inquiry/notice").then(({ data }) => {
      if (pending !== request) return false;
      if (String(data?.result) !== "0" || !Number.isSafeInteger(data.count) || data.count < 0) {
        notice.failed = true;
        notice.count = null;
        return false;
      }
      notice.count = data.count;
      return true;
    }, () => {
      if (pending === request) {
        notice.failed = true;
        notice.count = null;
      }
      return false;
    }).finally(() => {
      if (pending === request) {
        pending = undefined;
        notice.loading = false;
      }
    });
    pending = request;
    return request;
  }

  function afterUpdate() {
    // 更新確定前に開始した取得は共有せず、遅れて届いても反映しない。
    pending = undefined;
    notice.count = null;
    return load();
  }

  return notice;
}

export function useInquiryNotice() {
  return useNuxtApp().$inquiryNotice;
}
