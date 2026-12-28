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

        /** 体脂肪率 */
        @Mask
        @JsonProperty("body_fat_percentage")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private BigDecimal bodyFatPercentage;

        /** 筋肉量 */
        @Mask
        @JsonProperty("muscle_mass")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private BigDecimal muscleMass;

        /** 腹囲 */
        @Mask
        @JsonProperty("waist_circumference")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private BigDecimal waistCircumference;

        /** 体脂肪量 */
        @Mask
        @JsonProperty("body_fat_mass")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private BigDecimal bodyFatMass;

        /** 除脂肪体重 */
        @Mask
        @JsonProperty("lean_body_mass")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private BigDecimal leanBodyMass;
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
         * @return 健康情報ID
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
         * 体脂肪率を返す。
         *
         * @return 体脂肪率、未登録時はnull
         */
        public BigDecimal getBodyFatPercentage() {
            return bodyFatPercentage;
        }

        /**
         * 体脂肪率を設定する。
         *
         * @param bodyFatPercentage
         *     体脂肪率、未登録時はnull
         */
        public void setBodyFatPercentage(BigDecimal bodyFatPercentage) {
            this.bodyFatPercentage = bodyFatPercentage;
        }


        /**
         * 筋肉量を返す。
         *
         * @return 筋肉量、未登録時はnull
         */
        public BigDecimal getMuscleMass() {
            return muscleMass;
        }

        /**
         * 筋肉量を設定する。
         *
         * @param muscleMass
         *     筋肉量、未登録時はnull
         */
        public void setMuscleMass(BigDecimal muscleMass) {
            this.muscleMass = muscleMass;
        }


        /**
         * 腹囲を返す。
         *
         * @return 腹囲、未登録時はnull
         */
        public BigDecimal getWaistCircumference() {
            return waistCircumference;
        }

        /**
         * 腹囲を設定する。
         *
         * @param waistCircumference
         *     腹囲、未登録時はnull
         */
        public void setWaistCircumference(BigDecimal waistCircumference) {
            this.waistCircumference = waistCircumference;
        }


        /**
         * 体脂肪量を返す。
         *
         * @return 体脂肪量、未登録時はnull
         */
        public BigDecimal getBodyFatMass() {
            return bodyFatMass;
        }

        /**
         * 体脂肪量を設定する。
         *
         * @param bodyFatMass
         *     体脂肪量、未登録時はnull
         */
        public void setBodyFatMass(BigDecimal bodyFatMass) {
            this.bodyFatMass = bodyFatMass;
        }


        /**
         * 除脂肪体重を返す。
         *
         * @return 除脂肪体重、未登録時はnull
         */
        public BigDecimal getLeanBodyMass() {
            return leanBodyMass;
        }

        /**
         * 除脂肪体重を設定する。
         *
         * @param leanBodyMass
         *     除脂肪体重、未登録時はnull
         */
        public void setLeanBodyMass(BigDecimal leanBodyMass) {
            this.leanBodyMass = leanBodyMass;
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
         * @return 健康情報作成日時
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
