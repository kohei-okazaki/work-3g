package jp.co.ha.root.contents.note.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.validator.LengthMode;
import jp.co.ha.common.validator.annotation.Length;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.root.base.BaseRootApiRequest;

/**
 * メモ情報登録APIリクエスト情報
 *
 * @version 1.0.0
 */
public class NoteEntryApiRequest extends BaseRootApiRequest implements BaseApiRequest {

    /** 管理者サイトユーザログイン情報ID */
    @JsonProperty("seq_login_id")
    @NotNull(message = "seq_login_id is required")
    @Min(value = 0, message = "seq_login_id is positive")
    private Long seqRootLoginInfoId;
    /** UTF-8で30バイトまでのメモ件名。 */
    @JsonProperty("title")
    @NotBlank(message = "title is required")
    @Length(length = 30, mode = LengthMode.LESS_EQUAL, utf8Bytes = true,
            message = "title must be at most 30 UTF-8 bytes")
    private String title;
    /** メモ内容 */
    @JsonProperty("detail")
    @NotBlank(message = "detail is required")
    private String detail;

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

    /**
     * 件名を返す
     *
     * @return 件名
     */
    public String getTitle() {
        return title;
    }

    /**
     * 件名を設定する
     *
     * @param title
     *     件名
     */
    public void setTitle(String title) {
        this.title = title;
    }

    /**
     * メモ内容を返す
     *
     * @return メモ内容
     */
    public String getDetail() {
        return detail;
    }

    /**
     * メモ内容を設定する
     *
     * @param detail
     *     メモ内容
     */
    public void setDetail(String detail) {
        this.detail = detail;
    }

}
