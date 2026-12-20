package jp.co.ha.business.db.crud;

import jp.co.ha.db.entity.InquiryManagement;

/**
 * 問い合わせ管理情報の書き込みを定義する。
 *
 * @version 1.0.0
 */
public interface InquiryManagementWriteService {

    /**
     * 問い合わせ管理情報を登録する
     *
     * @param entity
     *     問い合わせ管理情報
     */
    void create(InquiryManagement entity);

    /**
     * 問い合わせ管理情報のステータスを更新する
     *
     * @param entity
     *     問い合わせ管理情報
     */
    void updateStatusById(InquiryManagement entity);
}
