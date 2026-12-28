import axios from "axios";
import { reactive } from "vue";
import { createInquiryNotice } from "../composables/useInquiryNotice.js";
import { resolveApiBaseURL } from "../utils/apiBaseURL.js";

const defaultAuth = () => ({ seq_login_id: "", roles: [] });

export default defineNuxtPlugin((nuxtApp) => {
  // 旧版が保存した JWT は読み込まず、テーマ設定を残して削除する。
  localStorage.removeItem("vuex");
  const config = useRuntimeConfig();
  const router = nuxtApp.$router;
  const base = resolveApiBaseURL(config.public, window.location);
  const authState = useState("auth", defaultAuth);
  let csrfToken = "";
  let pendingSession;
  let generation = 0;

  const clear = () => {
    generation++;
    pendingSession = undefined;
    csrfToken = "";
    authState.value = defaultAuth();
  };

  const store = {
    state: reactive({ auth: authState }),
    commit(type, payload = {}) {
      switch (type) {
        case "auth/clear":
          clear();
          break;
        case "auth/setSession":
          authState.value = {
            seq_login_id: payload.seq_login_id || "",
            roles: payload.roles || [],
          };
          break;
        case "auth/setUserData":
          authState.value.roles = payload.roles || [];
          break;
        default:
          throw new Error(`Unknown mutation: ${type}`);
      }
    },
    dispatch() {
      return Promise.resolve();
    },
  };

  const apiClient = axios.create({
    baseURL: base.href,
    withCredentials: true,
  });

  // 並行リクエストで匿名セッションを複数作らず、ログアウト後の古い応答も破棄する。
  const refresh = () => {
    if (pendingSession) return pendingSession;
    const started = generation;
    pendingSession = apiClient.get("session").then(({ data }) => {
      if (started !== generation) return false;
      if (!data?.csrf_token) throw new Error("セッションを確認できませんでした。");
      csrfToken = data.csrf_token;
      store.commit("auth/setSession", data);
      return Boolean(authState.value.seq_login_id);
    }).finally(() => {
      if (started === generation) pendingSession = undefined;
    });
    return pendingSession;
  };

  apiClient.interceptors.request.use(async (request) => {
    const target = new URL(apiClient.getUri(request), base);
    if (target.origin !== base.origin || !target.pathname.startsWith(base.pathname)) {
      throw new Error("管理 API 以外には送信できません。");
    }
    if (!["get", "head", "options"].includes(request.method)) {
      if (!csrfToken) await refresh();
      if (!csrfToken) throw new Error("セッションを確認できませんでした。");
      request.headers.set("X-CSRF-TOKEN", csrfToken);
    }
    return request;
  });

  const endSession = () => {
    clear();
    return router.replace("/login");
  };

  apiClient.interceptors.response.use(undefined, async (error) => {
    const status = error.response?.status;
    if (status === 401 && error.config?.url !== "login") {
      await endSession();
    } else if (status === 403 && error.config?.url !== "session") {
      // CSRF の期限切れと権限不足を区別する。失敗した更新は自動再送しない。
      const wasLoggedIn = Boolean(authState.value.seq_login_id);
      csrfToken = "";
      if (!(await refresh()) && wasLoggedIn) await endSession();
    }
    throw error;
  });

  const auth = {
    refresh,
    async loginWith(strategy, options = {}) {
      if (strategy !== "local") {
        throw new Error(`Unsupported auth strategy: ${strategy}`);
      }
      await apiClient.post("login", options.data || {});
      clear();
    },
    async logout() {
      await apiClient.post("logout");
      await endSession();
    },
  };

  const themeState = useState("themeDark", () => {
    return localStorage.getItem("themeDark") === "true";
  });

  const getVuetifyTheme = () => nuxtApp.$vuetifyInstance?.theme;

  const isDarkTheme = () => {
    const theme = getVuetifyTheme();
    return Boolean(
      theme?.current?.value?.dark ??
        theme?.global?.current?.value?.dark ??
        theme?.current?.dark ??
        theme?.global?.current?.dark ??
        themeState.value,
    );
  };

  const setTheme = (isDark) => {
    themeState.value = Boolean(isDark);
    localStorage.setItem("themeDark", String(themeState.value));

    const theme = getVuetifyTheme();
    if (theme?.change) {
      theme.change(themeState.value ? "dark" : "light");
    } else if (theme?.global?.name) {
      theme.global.name.value = themeState.value ? "dark" : "light";
    }
  };

  const vuetifyCompat = {
    theme: {
      get dark() {
        return isDarkTheme();
      },
      set dark(value) {
        setTheme(value);
      },
    },
    goTo(target) {
      const top = Number(target) || 0;
      window.scrollTo({ top, behavior: "smooth" });
    },
  };

  setTheme(themeState.value);

  nuxtApp.vueApp.config.globalProperties.$store = store;
  nuxtApp.vueApp.config.globalProperties.$auth = auth;
  nuxtApp.vueApp.config.globalProperties.$axios = apiClient;
  nuxtApp.vueApp.config.globalProperties.$vuetify = vuetifyCompat;
  nuxtApp.vueApp.config.globalProperties.$isDarkTheme = isDarkTheme;
  nuxtApp.vueApp.config.globalProperties.$setDarkTheme = setTheme;
  nuxtApp.vueApp.config.globalProperties.$isValidForm = async (formRef) => {
    if (!formRef?.validate) {
      return true;
    }

    const result = await formRef.validate();
    return result === true || result?.valid === true;
  };

  return {
    provide: {
      store,
      inquiryNotice: createInquiryNotice(store, apiClient),
      auth,
      axios: apiClient,
      vuetify: vuetifyCompat,
      isDarkTheme,
      setDarkTheme: setTheme,
    },
  };
});
