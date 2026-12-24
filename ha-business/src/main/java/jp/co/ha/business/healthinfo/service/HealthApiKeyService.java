package jp.co.ha.business.healthinfo.service;

import java.util.Optional;

import jp.co.ha.business.exception.BusinessException;

/**
 * 健康情報APIの外部キーと登録専用の一時キーを管理する。
 *
 * @version 1.0.0
 */
public interface HealthApiKeyService {

    /**
     * 本人確認後、既存の外部キーを置き換える。
     *
     * @param userId
     *     認証本人のID
     * @param version
     *     ログイン時の認証世代
     * @param currentPassword
     *     現在のパスワード
     * @param workoutAllowed
     *     運動操作への明示的な許可
     * @return 発行時だけ表示するキー。本人確認に失敗した場合は空
     */
    Optional<String> issueExternal(long userId, long version, String currentPassword, boolean workoutAllowed);

    /**
     * 本人確認後、外部キーを失効させる。
     *
     * @param userId
     *     認証本人のID
     * @param version
     *     ログイン時の認証世代
     * @param currentPassword
     *     現在のパスワード
     * @return 本人確認に成功した場合はtrue
     */
    boolean revokeExternal(long userId, long version, String currentPassword);

    /**
     * サーバーからの登録一件に使う一時キーを発行する。
     *
     * @param userId
     *     登録対象の利用者ID
     * @return 登録専用の一時キー
     * @throws BusinessException
     *     利用者が存在しない場合
     */
    String issueRegistration(long userId) throws BusinessException;
}
