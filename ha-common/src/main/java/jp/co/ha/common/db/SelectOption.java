package jp.co.ha.common.db;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.util.Builder;
import jp.co.ha.common.util.StringUtil;

/**
 * 検索オプション<br>
 * 検索における共通事項をまとめて保持するクラス
 *
 * @version 1.0.0
 */
public class SelectOption {

    /** ソートマップ */
    private final Map<String, SortType> ORDER_BY_MAP;
    /** 検索上限数 */
    private final int LIMIT;
    /** 検索結果の取得開始位置と取得件数を指定するページ条件。 */
    private final Pageable PAGEABLE;

    /**
     * 検索オプションのビルダー
     *
     * @version 1.0.0
     */
    public static class SelectOptionBuilder implements Builder<SelectOption> {

        /* 任意項目 */
        /** ソートマップ */
        private Map<String, SortType> orderByMap = new LinkedHashMap<>();
        /** 検索上限数 */
        private int limit = 10000;
        /** 検索結果の取得開始位置と取得件数を指定するページ条件。 */
        private Pageable pageable;

        /**
         * 上限数とページ条件を検証して検索オプションを生成する。
         *
         * @return 検索オプション
         * @throws IllegalArgumentException
         *     検索上限数またはページ指定が不正な場合
         */
        @Override
        public SelectOption build() {
            if (limit < 0) {
                throw new IllegalArgumentException("検索上限数は0以上で指定してください");
            }
            if (pageable != null) {
                requirePage(pageable);
            }
            return new SelectOption(this);
        }

        /**
         * 指定したカラムでのソートを設定
         *
         * @param column
         *     カラム
         * @param sortType
         *     昇順/降順の列挙
         * @return 指定された条件を反映した、このビルダー
         */
        public SelectOptionBuilder orderBy(String column, SortType sortType) {
            orderByMap.put(column, sortType);
            return this;
        }

        /**
         * limitを設定
         *
         * @param limit
         *     検索上限数
         * @return 指定された条件を反映した、このビルダー
         */
        public SelectOptionBuilder limit(int limit) {
            this.limit = limit;
            return this;
        }

        /**
         * pageableを設定
         *
         * @param pageable
         *     検索結果の取得位置と最大件数を指定するページ条件
         * @return 指定された条件を反映した、このビルダー
         */
        public SelectOptionBuilder pageable(Pageable pageable) {
            this.pageable = pageable;
            return this;
        }

    }

    /**
     * DB検索のソートの列挙体
     *
     * @version 1.0.0
     */
    public static enum SortType {

        /** 昇順 */
        ASC,
        /** 降順 */
        DESC;

    }

    /**
     * コンストラクタ<br>
     * ビルダーからのみインスタンスの生成を行うためprivateにする
     *
     * @param builder
     *     SelectOptionのビルダー
     */
    private SelectOption(SelectOptionBuilder builder) {
        this.ORDER_BY_MAP = builder.orderByMap;
        this.LIMIT = builder.limit;
        this.PAGEABLE = builder.pageable;
    }

    /**
     * ページ指定がある場合に、DBで取得できる範囲かを確認する。
     *
     * @param page
     *     ページ指定
     * @return 検証済みのページ指定
     * @throws IllegalArgumentException
     *     ページ未指定、負の開始位置または正でない取得件数の場合
     */
    public static Pageable requirePage(Pageable page) {
        if (page == null || page.isUnpaged() || page.getOffset() < 0 || page.getPageSize() <= 0) {
            throw new IllegalArgumentException("開始位置は0以上、ページ件数は1以上で指定してください");
        }
        return page;
    }

    /**
     * ORDER BY句を文字列表現で返す
     *
     * @return ORDER BY句の文字列表現
     */
    public String getOrderBy() {
        StringJoiner sj = new StringJoiner(StringUtil.COMMA);
        ORDER_BY_MAP.entrySet()
                .stream()
                .map(e -> e.getKey() + StringUtil.SPACE + e.getValue())
                .forEach(e -> sj.add(e));
        return sj.toString();
    }

    /**
     * limitを返す
     *
     * @return 検索上限数
     */
    public int getLimit() {
        return LIMIT;
    }

    /**
     * Pageableを返す
     *
     * @return 検索の取得位置と最大件数を表すページ条件
     */
    public Pageable getPageable() {
        return PAGEABLE;
    }

}
