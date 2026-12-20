package jp.co.ha.root.contents.inquiry.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.business.inquiry.service.InquiryManagementService.Status;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.root.base.BaseRootApiRequest;

/**
 * 問い合わせ情報編集APIリクエスト情報
 *
 * @version 1.0.0
 */
public class InquiryEditApiRequest extends BaseRootApiRequest implements BaseApiRequest {

    /** 問い合わせに設定する新しい対応状況 */
    @JsonProperty("status")
    @NotNull(message = "status is required")
    private Status status;

    /** 管理者サイトユーザログイン情報ID */
    @JsonProperty("seq_login_id")
    @NotNull(message = "seq_login_id is required")
    @Min(value = 0, message = "seq_login_id is positive")
    private Long seqRootLoginInfoId;

    /**
     * 問い合わせの更新後に適用する対応状況を返す。
     *
     * @return 問い合わせに設定する新しい対応状況
     */
    public Status getStatus() {
        return status;
    }

    /**
     * 問い合わせに適用する対応状況を設定する。
     *
     * @param status
     *     問い合わせに設定する新しい対応状況
     */
    public void setStatus(Status status) {
        this.status = status;
    }

    /**
     * 管理者サイトユーザログイン情報IDを返す
     *
     * @return 管理者サイトユーザログイン情報ID
     */
    public Long getSeqRootLoginInfoId() {
        return seqRootLoginInfoId;
    }

    /**
     * 管理者サイトユーザログイン情報IDを設定する
     *
     * @param seqRootLoginInfoId
     *     管理者サイトユーザログイン情報ID
     */
    public void setSeqRootLoginInfoId(Long seqRootLoginInfoId) {
        this.seqRootLoginInfoId = seqRootLoginInfoId;
    }

}
