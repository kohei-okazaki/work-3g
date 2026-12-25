import { reactive } from "vue";
import { apiErrorMessage } from "./usePagedList.js";

export function mutationErrorMessage(error, fallback) {
  if (error.response?.status === 403) return "この操作を行う権限がありません。";
  // API の検証結果と共通クライアントのメッセージを優先し、Axios 固有の文言は表示しない。
  return apiErrorMessage(error.response?.data, error.isAxiosError ? fallback : error.message || fallback);
}

// 編集用の値だけをコピーし、保存時も選択した行の ID と所有者を使う。
export function useRowEdit(list, { resource, itemKey, name, toDraft, toPayload, allowCreate = false }) {
  const { $axios } = useNuxtApp();
  let selected;
  let initial = {};
  const editor = reactive({
    show: false,
    creating: false,
    busy: false,
    error: "",
    draft: {},
    get dirty() {
      return Object.keys(initial).some(
        key => String(editor.draft[key] ?? "") !== String(initial[key] ?? ""),
      );
    },
    open,
    reset,
    save,
  });

  function open(item) {
    if (editor.busy || !list.canWrite) return;
    if (item == null && !allowCreate) return;
    if (item != null && (!list.canRead || list.stale || list.loading || item[itemKey] == null)) return;
    selected = item;
    initial = toDraft(item);
    editor.draft = { ...initial };
    editor.creating = item == null;
    editor.error = "";
    list.success = "";
    editor.show = true;
  }

  function reset() {
    editor.draft = Object.fromEntries(Object.keys(initial).map(key => [key, ""]));
    editor.error = "";
  }

  async function save() {
    if (editor.busy || !editor.show || !list.canWrite || (!editor.creating && !list.canRead)) return;
    editor.busy = true;
    editor.error = "";
    const action = editor.creating ? "登録" : "更新";
    const fallback = `${name}を${action}できませんでした。`;
    try {
      const payload = toPayload(editor.draft, selected);
      const { data } = editor.creating
        ? await $axios.post(resource, payload)
        : await $axios.put(`${resource}/${selected[itemKey]}`, payload);
      if (String(data?.result) !== "0") {
        editor.error = apiErrorMessage(data, fallback);
        return;
      }
      editor.show = false;
      list.success = `${name}を${action}しました。`;
      // 再計算を含む確定値は一覧の再取得まで不明。保存前の行から再編集させない。
      if (!editor.creating) list.stale = true;
      if (list.canRead) await list.load(editor.creating ? 1 : list.page);
    } catch (error) {
      editor.error = mutationErrorMessage(error, fallback);
    } finally {
      editor.busy = false;
    }
  }

  return editor;
}
