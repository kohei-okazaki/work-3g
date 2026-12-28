package jp.co.ha.dashboard.healthinfo.dto;

import jakarta.validation.constraints.NotBlank;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.type.RegexType;
import jp.co.ha.common.validator.annotation.Pattern;

/**
 * 健康情報CSVアップロードモデル
 *
 * @version 1.0.0
 */
public class HealthInfoCsvUploadModel {

    /** ユーザID */
    @NotBlank(message = "ユーザIDが未指定です")
    private String seqUserId;
    /** 身長 */
    @Mask
    @NotBlank(message = "身長が未指定です")
    @Pattern(regixPattern = RegexType.DECIMAL, message = "身長が半角数字とピリオドでありません")
    private String height;
    /** 体重 */
    @Mask
    @NotBlank(message = "体重が未指定です")
    @Pattern(regixPattern = RegexType.DECIMAL, message = "体重が半角数字とピリオドでありません")
    private String weight;

    /** 体脂肪率 */
    @Mask
    private String bodyFatPercentage;

    /** 筋肉量 */
    @Mask
    private String muscleMass;

    /** 腹囲 */
    @Mask
    private String waistCircumference;

    /**
     * ユーザIDを返す
     *
     * @return ユーザID
     */
    public String getSeqUserId() {
        return seqUserId;
    }

    /**
     * ユーザIDを設定する
     *
     * @param seqUserId
     *     ユーザID
     */
    public void setSeqUserId(String seqUserId) {
        this.seqUserId = seqUserId;
    }

    /**
     * 身長を返す
     *
     * @return 計測した身長（cm）
     */
    public String getHeight() {
        return height;
    }

    /**
     * 身長を設定する
     *
     * @param height
     *     身長
     */
    public void setHeight(String height) {
        this.height = height;
    }

    /**
     * 体重を返す
     *
     * @return 計測した体重（kg）
     */
    public String getWeight() {
        return weight;
    }

    /**
     * 体重を設定する
     *
     * @param weight
     *     体重
     */
    public void setWeight(String weight) {
        this.weight = weight;
    }

    /**
     * 体脂肪率を返す。
     *
     * @return 体脂肪率、未登録時はnull
     */
    public String getBodyFatPercentage() {
        return bodyFatPercentage;
    }

    /**
     * 体脂肪率を設定する。
     *
     * @param bodyFatPercentage
     *     体脂肪率、未登録時はnull
     */
    public void setBodyFatPercentage(String bodyFatPercentage) {
        this.bodyFatPercentage = bodyFatPercentage;
    }


    /**
     * 筋肉量を返す。
     *
     * @return 筋肉量、未登録時はnull
     */
    public String getMuscleMass() {
        return muscleMass;
    }

    /**
     * 筋肉量を設定する。
     *
     * @param muscleMass
     *     筋肉量、未登録時はnull
     */
    public void setMuscleMass(String muscleMass) {
        this.muscleMass = muscleMass;
    }


    /**
     * 腹囲を返す。
     *
     * @return 腹囲、未登録時はnull
     */
    public String getWaistCircumference() {
        return waistCircumference;
    }

    /**
     * 腹囲を設定する。
     *
     * @param waistCircumference
     *     腹囲、未登録時はnull
     */
    public void setWaistCircumference(String waistCircumference) {
        this.waistCircumference = waistCircumference;
    }

}
