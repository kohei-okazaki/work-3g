package jp.co.ha.business.user.service;

/**
 * 管理者の登録と初期権限の割り当て。
 *
 * @version 1.0.0
 */
public interface AdministratorRegistrationService {

    /**
     * 初期パスワードを検証して管理者を登録する。
     *
     * @param password
     *     入力パスワード
     * @param confirmation
     *     確認用パスワード
     * @return 登録した管理者サイトユーザログイン情報ID
     */
    Long register(String password, String confirmation);
}
