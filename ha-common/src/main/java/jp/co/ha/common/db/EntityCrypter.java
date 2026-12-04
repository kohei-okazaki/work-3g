package jp.co.ha.common.db;

/**
 * Entityの暗号/復号インターフェース
 *
 * @version 1.0.0
 */
public interface EntityCrypter {

    /**
     * 指定されたEntityクラスの暗号化を行う
     *
     * @param entity
     *     Entityクラス
     * @throws jp.co.ha.common.exception.SystemRuntimeException
     *     暗号化対象のフィールドを読み出しまたは更新できなかった場合
     */
    void encrypt(Object entity);

    /**
     * 指定されたEntityクラスの復号を行う
     *
     * @param entity
     *     Entityクラス
     * @throws jp.co.ha.common.exception.SystemRuntimeException
     *     復号対象のフィールドを読み出しまたは更新できなかった場合
     */
    void decrypt(Object entity);
}
