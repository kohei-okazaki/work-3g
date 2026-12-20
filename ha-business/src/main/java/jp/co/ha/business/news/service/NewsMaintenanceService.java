package jp.co.ha.business.news.service;

import jp.co.ha.common.exception.BaseException;

/**
 * 管理者によるお知らせの編集と削除。
 *
 * @version 1.0.0
 */
public interface NewsMaintenanceService {

    /**
     * 管理情報と本文を順に削除してから通知する。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return 対象が存在して削除した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean delete(Long seqNewsInfoId) throws BaseException;

    /**
     * 公開中のお知らせのキー、ID、タグを維持して本文を差し替える。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @param title
     *     題名
     * @param date
     *     掲載日
     * @param detail
     *     本文
     * @return 対象が存在して更新した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean edit(Long seqNewsInfoId, String title, String date, String detail) throws BaseException;
}
