package jp.co.ha.business.api.healthinfoapp.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.type.RegexType;
import jp.co.ha.common.validator.annotation.Pattern;
import jp.co.ha.common.validator.annotation.Required;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 健康情報照会APIリクエストクラス
 *
 * @version 1.0.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class HealthInfoReferenceApiRequest extends BaseAppApiRequest
        implements BaseApiRequest {

    /** 健康情報ID */
    @Required(message = "seq_health_info_idが未設定です")
    @Pattern(regixPattern = RegexType.HALF_NUMBER, message = "seq_health_info_idが半角数字でありません")
    @JsonProperty("seq_health_info_id")
    private Long seqHealthInfoId;

    /**
     * 健康情報IDを返す
     *
     * @return 対象の健康情報レコードを特定するID
     */
    public Long getSeqHealthInfoId() {
        return seqHealthInfoId;
    }

    /**
     * 健康情報IDを設定する
     *
     * @param seqHealthInfoId
     *     健康情報ID
     */
    public void setSeqHealthInfoId(Long seqHealthInfoId) {
        this.seqHealthInfoId = seqHealthInfoId;
    }

}
