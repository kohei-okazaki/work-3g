package jp.co.ha.business.api.healthinfoapp.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.validator.annotation.Length;
import jp.co.ha.common.web.form.BaseForm;

/**
 * RestAPIの基底リクエストクラス
 *
 * @version 1.0.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public abstract class BaseAppApiRequest implements BaseForm {

    /** ユーザID */
    @JsonIgnore
    @NotNull(message = "seqUserIdが未指定です")
    private Long seqUserId;
    /** APIキー */
    @Mask
    @JsonIgnore
    @NotBlank(message = "apiKeyが未指定です")
    @Length(message = "apiKeyが64byteではありません", length = 64)
    private String apiKey;

    /**
     * ユーザIDを返す
     *
     * @return ユーザID
     */
    public Long getSeqUserId() {
        return seqUserId;
    }

    /**
     * ユーザIDを設定する
     *
     * @param seqUserId
     *     ユーザID
     */
    public void setSeqUserId(Long seqUserId) {
        this.seqUserId = seqUserId;
    }

    /**
     * APIキーを返す
     *
     * @return 認証用のAPIキー
     */
    public String getApiKey() {
        return apiKey;
    }

    /**
     * APIキーを設定する
     *
     * @param apiKey
     *     APIキー
     */
    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

}
