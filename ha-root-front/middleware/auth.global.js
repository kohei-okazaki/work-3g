export default defineNuxtRouteMiddleware(async (to) => {
  if (to.meta.auth === false || to.path === "/login" || to.path === "/user/entry") {
    return;
  }

  const { $auth, $store } = useNuxtApp();
  if ($store.state.auth.seq_login_id) return;
  try {
    if (await $auth.refresh()) return;
  } catch {
    // セッションを確認できない場合も保護画面を表示しない。
    $store.commit("auth/clear");
  }
  return navigateTo("/login");
});
