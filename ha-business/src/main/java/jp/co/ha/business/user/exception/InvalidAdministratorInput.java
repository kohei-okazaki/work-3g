package jp.co.ha.business.user.exception;

/**
 * 管理者の登録・更新を開始できない業務上の入力エラー。
 *
 * @version 1.0.0
 */
public class InvalidAdministratorInput extends RuntimeException {

    /** 直列化バージョン */
    private static final long serialVersionUID = 1L;

    /**
     * 入力値を含めずにエラー内容を通知する。
     *
     * @param message
     *     エラー内容
     */
    public InvalidAdministratorInput(String message) {
        super(message);
    }
}
