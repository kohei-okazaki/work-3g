package jp.co.ha.db.entity;

import java.time.LocalDate;

/**
 * 原表の承認済みの版情報と作成元の試行を保持する。
 *
 * @version 1.0.0
 */
public class FoodVersion {

    /** 成分表版ID */
    private Long versionId;
    /** 取込ID */
    private final Long importId;
    /** 成分表の版名 */
    private final String edition;
    /** 公表年月（YYYY-MM） */
    private final String publicationMonth;
    /** 原表更新日 */
    private final LocalDate updatedOn;
    /** 訂正日。訂正なしは未指定 */
    private final LocalDate correctionDate;
    /** 同日訂正順 */
    private final int correctionNo;
    /** 出典文 */
    private final String citation;
    /** 出典URL */
    private final String sourceUrl;
    /** レイアウト識別子 */
    private final String layoutId;
    /** 正誤表との照合結果。省略可 */
    private final String verificationNote;

    /**
     * 採番前の登録内容を保持する。
     *
     * @param importId
     *     取込ID
     * @param edition
     *     成分表の版名
     * @param publicationMonth
     *     公表年月（YYYY-MM）
     * @param updatedOn
     *     原表更新日
     * @param correctionDate
     *     訂正日。訂正なしは未指定
     * @param correctionNo
     *     同日訂正順
     * @param citation
     *     出典文
     * @param sourceUrl
     *     出典URL
     * @param layoutId
     *     レイアウト識別子
     * @param verificationNote
     *     正誤表との照合結果。省略可
     */
    public FoodVersion(
            Long importId, String edition, String publicationMonth, LocalDate updatedOn,
            LocalDate correctionDate, int correctionNo, String citation, String sourceUrl,
            String layoutId, String verificationNote) {
        this.importId = importId;
        this.edition = edition;
        this.publicationMonth = publicationMonth;
        this.updatedOn = updatedOn;
        this.correctionDate = correctionDate;
        this.correctionNo = correctionNo;
        this.citation = citation;
        this.sourceUrl = sourceUrl;
        this.layoutId = layoutId;
        this.verificationNote = verificationNote;
    }

    /**
     * 成分表版IDを返す。
     *
     * @return 成分表版ID
     */
    public Long getVersionId() {
        return versionId;
    }

    /**
     * 取込IDを返す。
     *
     * @return 取込ID
     */
    public Long getImportId() {
        return importId;
    }

    /**
     * 成分表の版名を返す。
     *
     * @return 成分表の版名
     */
    public String getEdition() {
        return edition;
    }

    /**
     * 公表年月（YYYY-MM）を返す。
     *
     * @return 公表年月（YYYY-MM）
     */
    public String getPublicationMonth() {
        return publicationMonth;
    }

    /**
     * 原表更新日を返す。
     *
     * @return 原表更新日
     */
    public LocalDate getUpdatedOn() {
        return updatedOn;
    }

    /**
     * 訂正日を返す。
     *
     * @return 訂正日。訂正なしは未指定
     */
    public LocalDate getCorrectionDate() {
        return correctionDate;
    }

    /**
     * 同日訂正順を返す。
     *
     * @return 同日訂正順
     */
    public int getCorrectionNo() {
        return correctionNo;
    }

    /**
     * 出典文を返す。
     *
     * @return 出典文
     */
    public String getCitation() {
        return citation;
    }

    /**
     * 出典URLを返す。
     *
     * @return 出典URL
     */
    public String getSourceUrl() {
        return sourceUrl;
    }

    /**
     * レイアウト識別子を返す。
     *
     * @return レイアウト識別子
     */
    public String getLayoutId() {
        return layoutId;
    }

    /**
     * 正誤表との照合結果を返す。
     *
     * @return 正誤表との照合結果。省略可
     */
    public String getVerificationNote() {
        return verificationNote;
    }

    /**
     * JDBC の採番結果を設定する。
     *
     * @param versionId
     *     成分表版ID
     */
    public void setVersionId(Long versionId) {
        this.versionId = versionId;
    }
}
