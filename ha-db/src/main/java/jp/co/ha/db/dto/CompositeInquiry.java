package jp.co.ha.db.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Mask;

/**
 * 問い合わせと状態・種別の表示情報。
 *
 * @param seqInquiryMngId
 *     問い合わせID。
 * @param seqUserId
 *     ユーザID
 * @param responderLoginId
 *     対応者ログイン情報ID
 * @param inquiryStatus
 *     問い合わせステータス
 * @param inquiryStatusName
 *     問い合わせステータス名
 * @param inquiryType
 *     問い合わせ種別
 * @param inquiryTypeName
 *     問い合わせ種別名
 * @param title
 *     タイトル
 * @param s3Key
 *     S3キー
 * @param regDate
 *     登録日時
 * @param updateDate
 *     更新日時
 * @version 1.0.0
 */
@Entity
public record CompositeInquiry(
        Long seqInquiryMngId,
        @Mask Long seqUserId,
        Long responderLoginId,
        String inquiryStatus,
        String inquiryStatusName,
        String inquiryType,
        String inquiryTypeName,
        @Mask String title,
        @Mask String s3Key,
        LocalDateTime regDate,
        LocalDateTime updateDate) implements Serializable {

    /** ログに項目の値が展開されるのを防ぐ。 */
    @Override
    public String toString() {
        return "CompositeInquiry[****]";
    }
}
