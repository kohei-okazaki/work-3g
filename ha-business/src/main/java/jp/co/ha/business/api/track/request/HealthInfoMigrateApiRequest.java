package jp.co.ha.business.api.track.request;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 健康情報連携APIのリクエスト情報クラス
 *
 * @version 1.0.0
 */
public class HealthInfoMigrateApiRequest extends BaseTrackApiRequest
        implements BaseApiRequest {

    /** ユーザID */
    @JsonProperty("seq_user_id")
    private Long seqUserId;
    /** 健康情報リスト */
    @JsonProperty("health_infos")
    private List<HealthInfo> healthInfoList;
    /** 健康情報蓄積APIDB移行フラグ */
    @JsonProperty("migrate_flg")
    private boolean migrateFlg;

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
     * 健康情報リストを返す
     *
     * @return 連携先へ送信する健康情報の一覧
     */
    public List<HealthInfo> getHealthInfoList() {
        return healthInfoList;
    }

    /**
     * 健康情報リストを設定する
     *
     * @param healthInfoList
     *     健康情報リスト
     */
    public void setHealthInfoList(List<HealthInfo> healthInfoList) {
        this.healthInfoList = healthInfoList;
    }

    /**
     * 健康情報蓄積APIDB移行フラグを返す
     *
     * @return 連携先へのデータ移行を指定するフラグ
     */
    public boolean getMigrateFlg() {
        return migrateFlg;
    }

    /**
     * 健康情報蓄積APIDB移行フラグを設定する
     *
     * @param migrateFlg
     *     健康情報蓄積APIDB移行フラグ
     */
    public void setMigrateFlg(boolean migrateFlg) {
        this.migrateFlg = migrateFlg;
    }

    /**
     * 健康情報
     * 
     * @version 1.0.0
     */
    public static class HealthInfo {

        /** 健康情報ID */
        @JsonProperty("seq_health_info_id")
        private Long seqHealthInfoId;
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
        /** 身長と体重から算出した体格指数（BMI） */
        @JsonProperty("bmi")
        private BigDecimal bmi;
        /** 標準体重 */
        @JsonProperty("standard_weight")
        private BigDecimal standardWeight;
        /** 健康情報作成日時 */
        @JsonProperty("created_at")
        @JsonFormat(pattern = "yyyy/MM/dd HH:mm:ss", timezone = "Asia/Tokyo")
        private LocalDateTime createdAt;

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
         * @return 連携元の健康情報作成日時
         */
        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        /**
         * 健康情報作成日時を設定する
         *
         * @param createdAt
         *     健康情報作成日時
         */
        public void setCreatedAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
        }

    }

}
