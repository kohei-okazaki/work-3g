package jp.co.ha.batch.healthInfoFileRegist;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.constraints.AssertTrue;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.common.log.annotation.Mask;

/**
 * 一括登録ファイルに含まれるユーザIDと健康情報の明細を保持する。
 *
 * @version 1.0.0
 */
public class HealthInfoFileRegistDto {

    /** ユーザID */
    @JsonProperty("seq_user_id")
    private Long seqUserId;
    /** 健康情報要求情報リスト */
    @JsonProperty("health_info_request_data_list")
    private List<HealthInfoRequestData> healthInfoRequestDataList = new ArrayList<>();

    /**
     * ユーザIDを返す
     *
     * @return 登録者のユーザID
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
     * 健康情報要求情報リストを返す
     *
     * @return 同じユーザについて一括登録する健康情報の一覧
     */
    public List<HealthInfoRequestData> getHealthInfoRequestDataList() {
        return healthInfoRequestDataList;
    }

    /**
     * 健康情報要求情報リストを設定する
     *
     * @param healthInfoRequestDataList
     *     健康情報要求情報リスト
     */
    public void setHealthInfoRequestDataList(
            List<HealthInfoRequestData> healthInfoRequestDataList) {
        this.healthInfoRequestDataList = healthInfoRequestDataList;
    }

    /**
     * 健康情報必須情報
     *
     * @version 1.0.0
     */
    public static class HealthInfoRequestData {

        /** 身長 */
        @JsonProperty("height")
        private BigDecimal height;
        /** 体重 */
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

        /**
         * 身長を返す
         *
         * @return 登録する身長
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
         * @return 登録する体重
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
         * 体組成の入力値を検証する。
         *
         * @return 未登録または登録可能ならtrue
         */
        @JsonIgnore
        @AssertTrue(message = "体脂肪率は0超100未満、筋肉量は体重以下、各項目は1000未満の正数で小数3桁以内にしてください")
        public boolean isCompositionValid() {
            return new BodyComposition(bodyFatPercentage, muscleMass, waistCircumference)
                    .validFor(weight);
        }

    }
}
