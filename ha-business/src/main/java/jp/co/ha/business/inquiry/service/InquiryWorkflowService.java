package jp.co.ha.business.inquiry.service;

import jp.co.ha.business.inquiry.dto.InquiryDto;
import jp.co.ha.business.inquiry.service.InquiryManagementService.Status;
import jp.co.ha.common.exception.BaseException;

/**
 * 問い合わせの受付と管理者対応。
 *
 * @version 1.0.0
 */
public interface InquiryWorkflowService {

    /**
     * 問い合わせを登録し、登録に成功した場合に担当者へメールを送る。
     *
     * @param dto
     *     問い合わせ内容
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void submit(InquiryDto dto) throws BaseException;

    /**
     * 存在する問い合わせの状態と応答者を更新する。
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @param status
     *     対応状態
     * @param seqRootLoginInfoId
     *     対応者ログイン情報IDに設定する管理者サイトユーザログイン情報ID
     * @return 更新した場合は true
     */
    boolean respond(Long seqInquiryMngId, Status status, Long seqRootLoginInfoId);

    /**
     * 指定した状態の件数を数え、未定義のコードは未対応として扱う。
     *
     * @param code
     *     対応状態のコード
     * @return 該当件数
     */
    long countByStatus(String code);
}
