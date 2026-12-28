package jp.co.ha.root.contents.healthinfo.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiResponse;
import jp.co.ha.common.web.form.JsonEntity;
import jp.co.ha.root.base.BaseRootApiResponse;

/**
 * 健康情報一覧取得APIレスポンスクラス
 *
 * @version 1.0.0
 */
public class HealthInfoListApiResponse extends BaseRootApiResponse
        implements BaseApiResponse {

    /** 健康情報リスト */
    @JsonProperty("health_info_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<HealthInfoResponse> healthInfoResponseList;

    /**
     * 健康情報リストを返す
     *
     * @return 健康情報リスト
     */
    public List<HealthInfoResponse> getHealthInfoResponseList() {
        return healthInfoResponseList;
    }

    /**
     * 健康情報リストを設定する
     *
     * @param healthInfoResponseList
     *     健康情報リスト
     */
    public void setHealthInfoResponseList(
            List<HealthInfoResponse> healthInfoResponseList) {
        this.healthInfoResponseList = healthInfoResponseList;
    }

    /**
     * 健康情報レスポンス
     *
     * @version 1.0.0
     */
    public static class HealthInfoResponse extends JsonEntity {

        /** 健康情報ID */
        @JsonProperty("seq_health_info_id")
        private Long seqHealthInfoId;
        /** ユーザID */
        @JsonProperty("seq_user_id")
        private Long seqUserId;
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
        @JsonProperty("bmi")
        private BigDecimal bmi;
        /** 標準体重 */
        @JsonProperty("standard_weight")
        private BigDecimal standardWeight;
        /** BMIステータス */
        @JsonProperty("bmi_status")
        private BmiStatus bmiStatus;
        /** 健康情報作成日時 */
        @JsonProperty("health_info_reg_date")
        @JsonFormat(pattern = "yyyy/MM/dd HH:mm:ss", timezone = "Asia/Tokyo")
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
         * 身長を返す
         *
         * @return 身長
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
         * @return 体重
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
         * @return 標準体重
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
         * BMIステータスを返す
         *
         * @return BMIステータス
         */
        public BmiStatus getBmiStatus() {
            return bmiStatus;
        }

        /**
         * BMIステータスを設定する
         *
         * @param bmiStatus
         *     BMIステータス
         */
        public void setBmiStatus(BmiStatus bmiStatus) {
            this.bmiStatus = bmiStatus;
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

    /**
     * BMI の判定区分と一覧画面で表示する文言を保持する。
     *
     * @version 1.0.0
     */
    public static class BmiStatus {

        /** BMI の範囲に応じた判定区分 */
        @JsonProperty("status")
        private String status;
        /** BMI の判定区分に対応する表示メッセージ */
        @JsonProperty("message")
        private String message;

        /**
         * ステータスを返す
         *
         * @return BMI の判定区分
         */
        public String getStatus() {
            return status;
        }

        /**
         * ステータスを設定する
         *
         * @param status
         *     ステータス
         */
        public void setStatus(String status) {
            this.status = status;
        }

        /**
         * メッセージを返す
         *
         * @return 判定区分に対応する表示メッセージ
         */
        public String getMessage() {
            return message;
        }

        /**
         * メッセージを設定する
         *
         * @param message
         *     メッセージ
         */
        public void setMessage(String message) {
            this.message = message;
        }

    }
}
