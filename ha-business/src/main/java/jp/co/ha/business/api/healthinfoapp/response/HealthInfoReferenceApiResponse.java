package jp.co.ha.business.api.healthinfoapp.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiResponse;

/**
 * 健康情報照会APIレスポンスクラス
 *
 * @version 1.0.0
 */
public class HealthInfoReferenceApiResponse extends BaseAppApiResponse
        implements BaseApiResponse {

    /** 健康情報 */
    @JsonProperty("health_info")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private HealthInfo healthInfo;

    /**
     * 健康情報を返す
     *
     * @return 応答に含まれる健康情報の明細
     */
    public HealthInfo getHealthInfo() {
        return healthInfo;
    }

    /**
     * 健康情報を設定する
     *
     * @param healthInfo
     *     健康情報
     */
    public void setHealthInfo(HealthInfo healthInfo) {
        this.healthInfo = healthInfo;
    }

    /**
     * 健康情報照会API-healthinfo
     *
     * @version 1.0.0
     */
    public static class HealthInfo {

        /** 健康情報ID */
        @JsonProperty("seq_health_info_id")
        private Long seqHealthInfoId;
        /** 身長 */
        @Mask
        @JsonProperty("height")
        private BigDecimal height;
        /** 体重 */
        @Mask
        @JsonProperty("weight")
        private BigDecimal weight;
        /** 身長と体重から算出した体格指数（BMI） */
        @Mask
        @JsonProperty("bmi")
        private BigDecimal bmi;
        /** 標準体重 */
        @Mask
        @JsonProperty("standard_weight")
        private BigDecimal standardWeight;
        /** 健康情報作成日時 */
        @JsonProperty("reg_date")
        @JsonFormat(pattern = "yyyyMMddHHmmss", timezone = "Asia/Tokyo")
        private LocalDateTime healthInfoRegDate;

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

        /**
         * 身長を返す
         *
         * @return 計測した身長（cm）
         */
        public BigDecimal getHeight() {
            return height;
        }

        /**
         * 身長を設定する
         *
         * @param height
         *     身長
         */
        public void setHeight(BigDecimal height) {
            this.height = height;
        }

        /**
         * 体重を返す
         *
         * @return 計測した体重（kg）
         */
        public BigDecimal getWeight() {
            return weight;
        }

        /**
         * 体重を設定する
         *
         * @param weight
         *     体重
         */
        public void setWeight(BigDecimal weight) {
            this.weight = weight;
        }

        /**
         * BMIを返す
         *
         * @return 身長と体重から算出した体格指数（BMI）
         */
        public BigDecimal getBmi() {
            return bmi;
        }

        /**
         * BMIを設定する
         *
         * @param bmi
         *     身長と体重から算出した体格指数（BMI）
         */
        public void setBmi(BigDecimal bmi) {
            this.bmi = bmi;
        }

        /**
         * 標準体重を返す
         *
         * @return 身長を基に算出した標準体重（kg）
         */
        public BigDecimal getStandardWeight() {
            return standardWeight;
        }

        /**
         * 標準体重を設定する
         *
         * @param standardWeight
         *     標準体重
         */
        public void setStandardWeight(BigDecimal standardWeight) {
            this.standardWeight = standardWeight;
        }

        /**
         * 健康情報作成日時を返す
         *
         * @return 健康情報を登録した日時
         */
        public LocalDateTime getHealthInfoRegDate() {
            return healthInfoRegDate;
        }

        /**
         * 健康情報作成日時を設定する
         *
         * @param healthInfoRegDate
         *     健康情報作成日時
         */
        public void setHealthInfoRegDate(LocalDateTime healthInfoRegDate) {
            this.healthInfoRegDate = healthInfoRegDate;
        }
    }

}
