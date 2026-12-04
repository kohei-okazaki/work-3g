package jp.co.ha.business.api.node.response;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.business.healthInfo.type.GenderType;
import jp.co.ha.common.log.LogMessageFactory;
import jp.co.ha.common.web.form.BaseApiResponse;

/**
 * カロリー計算APIレスポンスクラス
 *
 * @version 1.0.0
 */
public class CalorieCalcApiResponse extends BaseNodeApiResponse
        implements BaseApiResponse {

    /** カロリー計算結果情報 */
    @JsonProperty("calorie_calc_result")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private CalorieCalcResult calorieCalcResult;
    /** ユーザ健康情報 */
    @JsonProperty("user_data")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private UserData userData;

    /**
     * カロリー計算結果情報
     *
     * @version 1.0.0
     */
    public static class CalorieCalcResult {

        /** 基礎代謝量 */
        @JsonProperty("base_metabolism")
        private BigDecimal baseMetabolism;
        /** 1日の消費カロリー */
        @JsonProperty("lost_calorie_per_day")
        private BigDecimal lostCaloriePerDay;

        /**
         * 基礎代謝量を返す
         *
         * @return 基礎代謝による消費カロリーの計算値
         */
        public BigDecimal getBaseMetabolism() {
            return baseMetabolism;
        }

        /**
         * 基礎代謝量を設定する
         *
         * @param baseMetabolism
         *     基礎代謝量
         */
        public void setBaseMetabolism(BigDecimal baseMetabolism) {
            this.baseMetabolism = baseMetabolism;
        }

        /**
         * 1日の消費カロリーを返す
         *
         * @return APIが算出した一日の消費カロリー
         */
        public BigDecimal getLostCaloriePerDay() {
            return lostCaloriePerDay;
        }

        /**
         * 1日の消費カロリーを設定する
         *
         * @param lostCaloriePerDay
         *     1日の消費カロリー
         */
        public void setLostCaloriePerDay(BigDecimal lostCaloriePerDay) {
            this.lostCaloriePerDay = lostCaloriePerDay;
        }

        @Override
        public String toString() {
            return LogMessageFactory.toString(this);
        }

    }

    /**
     * ユーザ健康情報
     *
     * @version 1.0.0
     */
    public static class UserData {

        /** 性別 */
        @JsonProperty("gender")
        private GenderType genderType;
        /** 年齢 */
        @JsonProperty("age")
        private Integer age;
        /** 身長 */
        @JsonProperty("height")
        private BigDecimal height;
        /** 体重 */
        @JsonProperty("weight")
        private BigDecimal weight;
        /** 生活活動代謝 */
        @JsonProperty("life_work_metabolism")
        private BigDecimal lifeWorkMetabolism;

        /**
         * 性別を返す
         *
         * @return ユーザの性別を表す区分
         */
        public GenderType getGenderType() {
            return genderType;
        }

        /**
         * 性別を設定する
         *
         * @param genderType
         *     性別
         */
        public void setGenderType(GenderType genderType) {
            this.genderType = genderType;
        }

        /**
         * 年齢を返す
         *
         * @return 計算対象者の年齢
         */
        public Integer getAge() {
            return age;
        }

        /**
         * 年齢を設定する
         *
         * @param age
         *     年齢
         */
        public void setAge(Integer age) {
            this.age = age;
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
         * 生活活動代謝を返す
         *
         * @return カロリー計算に使用する生活活動代謝
         */
        public BigDecimal getLifeWorkMetabolism() {
            return lifeWorkMetabolism;
        }

        /**
         * 生活活動代謝を設定する
         *
         * @param lifeWorkMetabolism
         *     生活活動代謝
         */
        public void setLifeWorkMetabolism(BigDecimal lifeWorkMetabolism) {
            this.lifeWorkMetabolism = lifeWorkMetabolism;
        }

        @Override
        public String toString() {
            return LogMessageFactory.toString(this);
        }
    }

    /**
     * カロリー計算結果情報を返す
     *
     * @return 基礎代謝と一日の消費カロリーを含む計算結果
     */
    public CalorieCalcResult getCalorieCalcResult() {
        return calorieCalcResult;
    }

    /**
     * カロリー計算結果情報を設定する
     *
     * @param calorieCalcResult
     *     カロリー計算結果情報
     */
    public void setCalorieCalcResult(CalorieCalcResult calorieCalcResult) {
        this.calorieCalcResult = calorieCalcResult;
    }

    /**
     * ユーザ健康情報を返す
     *
     * @return レスポンスに含まれる計算対象者の入力データ
     */
    public UserData getUserData() {
        return userData;
    }

    /**
     * ユーザ健康情報を設定する
     *
     * @param userData
     *     ユーザ健康情報
     */
    public void setUserData(UserData userData) {
        this.userData = userData;
    }

}
