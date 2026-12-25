import { reactive } from "vue";
import { apiErrorMessage } from "./usePagedList.js";
import { mutationErrorMessage } from "./useRowEdit.js";

// お知らせ・メモの一覧から、確認した行だけを削除する。
export function useContentDelete(list, { resource, itemKey, name }) {
  const { $axios } = useNuxtApp();
  const deletion = reactive({ pendingId: null, error: "", remove });

  async function remove(item) {
    const id = item[itemKey];
    if (id == null || !list.canRead || !list.canWrite || list.loading || list.stale || deletion.pendingId !== null) return;
    deletion.pendingId = id;
    deletion.error = "";
    list.success = "";
    const fallback = `${name}を削除できませんでした。`;
    try {
      const { data } = await $axios.delete(`${resource}/${id}`);
      if (String(data?.result) !== "0") {
        deletion.error = apiErrorMessage(data, fallback);
        return;
      }
      list.success = `${name}を削除しました。`;
      // 再取得に失敗しても、削除済みの行は操作対象に戻さない。
      list.items = list.items.filter(row => row[itemKey] !== id);
      const lastPageEmpty = !list.items.length && list.page === list.totalPage && list.page > 1;
      await list.load(lastPageEmpty ? list.page - 1 : list.page);
    } catch (error) {
      deletion.error = mutationErrorMessage(error, fallback);
    } finally {
      deletion.pendingId = null;
    }
  }

  return deletion;
}
