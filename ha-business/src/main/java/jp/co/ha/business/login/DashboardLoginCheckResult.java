package jp.co.ha.business.login;

import jp.co.ha.business.exception.DashboardErrorCode;

/**
 * ダッシュボードへのログイン可否と失敗時のエラーコードを保持する。
 *
 * @version 1.0.0
 */
public class DashboardLoginCheckResult {

    /** エラーカウント */
    private int errorCount = 0;
    /** エラーコード */
    private DashboardErrorCode errorCode;

    /**
     * エラーが存在するかどうかを返す
     *
     * @return 判定結果
     */
    public boolean hasError() {
        return errorCount > 0;
    }

    /**
     * エラーを追加する
     */
    public void addError() {
        this.errorCount++;
    }

    /**
     * エラーコードを返す
     *
     * @return ログイン情報が無効な理由を示すエラーコード。未設定の場合は {@code null}
     */
    public DashboardErrorCode getErrorCode() {
        return errorCode;
    }

    /**
     * エラーコードを設定する
     *
     * @param errorCode
     *     エラーコード
     */
    public void setErrorCode(DashboardErrorCode errorCode) {
        this.errorCode = errorCode;
    }

}
