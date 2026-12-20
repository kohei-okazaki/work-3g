package jp.co.ha.business.io.file.csv.model;

import java.math.BigDecimal;

import org.apache.commons.csv.CSVFormat;

/**
 * 日次ユーザ情報データ分析連携CSV Model
 *
 * @version 1.0.0
 */
public class DailyUserCsvModel {

    /** バッチで明細より先に出力する列名 */
    public static final String HEADER = CSVFormat.RFC4180.format(
            "seqUserId", "genderType", "birthDate", "deleteFlag", "passwordExpire",
            "remarks", "goalWeight", "regDate", "updateDate",
            "headerFlag", "footerFlag", "maskFlag", "enclosureCharFlag");

    /** ユーザID */
    private Long seqUserId;
    /** 性別 */
    private int genderType;
    /** 誕生日 */
    private String birthDate;
    /** 削除フラグ */
    private Boolean deleteFlag;
    /** パスワード有効期限 */
    private String passwordExpire;
    /** 備考 */
    private String remarks;
    /** 目標体重 */
    private BigDecimal goalWeight;
    /** 登録日時 */
    private String regDate;
    /** 更新日時 */
    private String updateDate;
    /** ヘッダーフラグ */
    private Boolean headerFlag;
    /** フッターフラグ */
    private Boolean footerFlag;
    /** マスクフラグ */
    private Boolean maskFlag;
    /** 囲い文字利用フラグ */
    private Boolean enclosureCharFlag;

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
     * 削除フラグを返す
     *
     * @return {@code true} の場合は論理削除済み
     */
    public Boolean getDeleteFlag() {
        return deleteFlag;
    }

    /**
     * 削除フラグを設定する
     *
     * @param deleteFlag
     *     削除フラグ
     */
    public void setDeleteFlag(Boolean deleteFlag) {
        this.deleteFlag = deleteFlag;
    }

    /**
     * 備考を返す
     *
     * @return ユーザに関する備考
     */
    public String getRemarks() {
        return remarks;
    }

    /**
     * 備考を設定する
     *
     * @param remarks
     *     備考
     */
    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    /**
     * パスワード有効期限を返す
     *
     * @return アカウント用パスワード有効期限
     */
    public String getPasswordExpire() {
        return passwordExpire;
    }

    /**
     * パスワード有効期限を設定する
     *
     * @param passwordExpire
     *     パスワード有効期限
     */
    public void setPasswordExpire(String passwordExpire) {
        this.passwordExpire = passwordExpire;
    }

    /**
     * 性別を返す
     *
     * @return CSVへ出力するユーザの性別区分
     */
    public int getGenderType() {
        return genderType;
    }

    /**
     * 性別を設定する
     *
     * @param genderType
     *     性別
     */
    public void setGenderType(int genderType) {
        this.genderType = genderType;
    }

    /**
     * 誕生日を返す
     *
     * @return ユーザの誕生日
     */
    public String getBirthDate() {
        return birthDate;
    }

    /**
     * 誕生日を設定する
     *
     * @param birthDate
     *     誕生日
     */
    public void setBirthDate(String birthDate) {
        this.birthDate = birthDate;
    }

    /**
     * 目標体重を返す
     *
     * @return ユーザが健康目標に設定した体重
     */
    public BigDecimal getGoalWeight() {
        return goalWeight;
    }

    /**
     * 目標体重を設定する
     *
     * @param goalWeight
     *     目標体重
     */
    public void setGoalWeight(BigDecimal goalWeight) {
        this.goalWeight = goalWeight;
    }

    /**
     * 登録日時を返す
     *
     * @return 登録日時
     */
    public String getRegDate() {
        return regDate;
    }

    /**
     * 登録日時を設定する
     *
     * @param regDate
     *     登録日時
     */
    public void setRegDate(String regDate) {
        this.regDate = regDate;
    }

    /**
     * 更新日時を返す
     *
     * @return 更新日時
     */
    public String getUpdateDate() {
        return updateDate;
    }

    /**
     * 更新日時を設定する
     *
     * @param updateDate
     *     更新日時
     */
    public void setUpdateDate(String updateDate) {
        this.updateDate = updateDate;
    }

    /**
     * ヘッダーフラグを返す
     *
     * @return ヘッダーフラグ。健康情報ファイルの先頭に列名を出力するか
     */
    public Boolean getHeaderFlag() {
        return headerFlag;
    }

    /**
     * ヘッダーフラグを設定する
     *
     * @param headerFlag
     *     ヘッダーフラグ
     */
    public void setHeaderFlag(Boolean headerFlag) {
        this.headerFlag = headerFlag;
    }

    /**
     * フッターフラグを返す
     *
     * @return フッターフラグ。健康情報ファイルの末尾に列名を出力するか
     */
    public Boolean getFooterFlag() {
        return footerFlag;
    }

    /**
     * フッターフラグを設定する
     *
     * @param footerFlag
     *     フッターフラグ
     */
    public void setFooterFlag(Boolean footerFlag) {
        this.footerFlag = footerFlag;
    }

    /**
     * マスクフラグを返す
     *
     * @return マスクフラグ。健康情報ファイルの出力値をマスクするか
     */
    public Boolean getMaskFlag() {
        return maskFlag;
    }

    /**
     * マスクフラグを設定する
     *
     * @param maskFlag
     *     マスクフラグ
     */
    public void setMaskFlag(Boolean maskFlag) {
        this.maskFlag = maskFlag;
    }

    /**
     * 囲い文字利用フラグを返す
     *
     * @return 囲い文字利用フラグ。CSVの各項目に囲み文字を付けるか
     */
    public Boolean getEnclosureCharFlag() {
        return enclosureCharFlag;
    }

    /**
     * 囲い文字利用フラグを設定する
     *
     * @param enclosureCharFlag
     *     囲い文字利用フラグ
     */
    public void setEnclosureCharFlag(Boolean enclosureCharFlag) {
        this.enclosureCharFlag = enclosureCharFlag;
    }

    /**
     * バッチが改行を付加するため、レコード区切りを含めずに列順を固定して整形する。
     *
     * @return CSVの明細1件
     */
    public String toCsvLine() {
        return CSVFormat.RFC4180.format(
                seqUserId, genderType, birthDate, deleteFlag, passwordExpire, remarks,
                goalWeight, regDate, updateDate, headerFlag, footerFlag,
                maskFlag, enclosureCharFlag);
    }
}
