package jp.co.ha.db.dto;

import java.time.LocalDateTime;

import jp.co.ha.common.log.annotation.Mask;

/**
 * 本文の保存先や利用者 ID を含まない問い合わせの取得結果。
 *
 * @param seqInquiryMngId
 *     問い合わせ管理 ID
 * @param title
 *     タイトル
 * @param inquiryStatus
 *     ステータスコード
 * @param inquiryStatusName
 *     ステータス名。有効なマスタがない場合は null
 * @param regDate
 *     登録日時
 * @version 1.0.0
 */
public record RecentInquiry(Long seqInquiryMngId, @Mask String title, String inquiryStatus,
        String inquiryStatusName, LocalDateTime regDate) {

    /** 自由入力のタイトルがログに展開されるのを防ぐ。 */
    @Override
    public String toString() {
        return "RecentInquiry[****]";
    }
}
