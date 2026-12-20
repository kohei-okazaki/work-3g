package jp.co.ha.business.db.crud;

import jp.co.ha.db.entity.NewsInfo;

/**
 * お知らせの書き込みを定義する。
 *
 * @version 1.0.0
 */
public interface NewsInfoWriteService {

    /**
     * お知らせ情報を登録する
     *
     * @param entity
     *     お知らせ情報
     */
    void create(NewsInfo entity);

    /**
     * お知らせ情報を更新する
     *
     * @param entity
     *     お知らせ情報
     */
    void update(NewsInfo entity);

    /**
     * 指定したお知らせ情報IDのお知らせ情報を削除する
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     */
    void delete(Long seqNewsInfoId);
}
