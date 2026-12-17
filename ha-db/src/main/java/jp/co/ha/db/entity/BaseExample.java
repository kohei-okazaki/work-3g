package jp.co.ha.db.entity;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.db.SelectOption;

/**
 * MyBatisの検索条件クラスに共通のオプションを保持する。
 * 各オプションは対応するSQLをマッパーのXMLに定義して利用する。
 * 行ロックの指定を使用するには、マッパーのSQLに行ロック処理を追加する必要がある。
 *
 * @version 1.0.0
 */
public abstract class BaseExample {

    /** マッパーから取得する行数の上限。 */
    protected Integer limit;
    /** マッパーで行ロックを要求するための指定。 */
    protected Boolean lock;
    /** マッパーの検索結果をページ分割する条件。 */
    protected Pageable pageable;

    /**
     * 検索上限数を返す
     *
     * @return 検索結果として取得する行数の上限
     */
    public Integer getLimit() {
        return limit;
    }

    /**
     * 検索上限数を設定する
     *
     * @param limit
     *     検索上限数
     * @throws IllegalArgumentException
     *     検索上限数が負の場合
     */
    public void setLimit(Integer limit) {
        if (limit != null && limit < 0) {
            throw new IllegalArgumentException("検索上限数は0以上で指定してください");
        }
        this.limit = limit;
    }

    /**
     * ロック有無を返す
     *
     * @return 行ロックを要求するかどうかの指定
     */
    public Boolean getLock() {
        return lock;
    }

    /**
     * ロック有無を設定する
     *
     * @param lock
     *     ロック有無
     */
    public void setLock(Boolean lock) {
        this.lock = lock;
    }

    /**
     * マッパーの検索結果をページ分割する条件を取得する。
     *
     * @return ページ位置と取得件数を指定する条件
     */
    public Pageable getPageable() {
        return pageable;
    }

    /**
     * マッパーの検索結果をページ分割する条件を設定する。
     *
     * @param pageable
     *     ページ位置と取得件数を指定する条件。ページ指定なしの場合はnull
     * @throws IllegalArgumentException
     *     開始位置・件数が不正、またはunpagedを指定した場合
     */
    public void setPageable(Pageable pageable) {
        this.pageable = pageable == null ? null : SelectOption.requirePage(pageable);
    }

}
