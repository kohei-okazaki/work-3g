package jp.co.ha.db;

import java.util.Map;

/**
 * MyBatisPagingItemReaderが渡すページ条件をSQL生成時に検証する。
 *
 * @version 1.0.0
 */
public final class BatchPaging {

    /** インスタンス化を禁止する。 */
    private BatchPaging() {
    }

    /**
     * 直接呼び出しでは開始位置と件数を検証する。Reader経由では整数の乗算が
     * オーバーフローした場合に同じ行を再取得しないよう、ページ番号とも照合する。
     *
     * @param parameters
     *     ReaderまたはMapperからの検索条件
     * @return 検証済みの開始位置
     * @throws IllegalArgumentException
     *     開始位置・件数が不正な場合、またはページ番号と一致しない場合
     */
    public static int offset(Map<String, ?> parameters) {
        if (!(parameters.get("_skiprows") instanceof Integer offset) || offset < 0
                || !(parameters.get("_pagesize") instanceof Integer size) || size <= 0) {
            throw new IllegalArgumentException("開始位置は0以上、ページ件数は1以上で指定してください");
        }
        if (parameters.containsKey("_page") && (!(parameters.get("_page") instanceof Integer page)
                || (long) page * size != offset)) {
            throw new IllegalArgumentException("ページ番号と開始位置が一致しません");
        }
        return offset;
    }
}
