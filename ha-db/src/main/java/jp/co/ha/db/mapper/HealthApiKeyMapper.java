package jp.co.ha.db.mapper;

import org.apache.ibatis.annotations.Param;

/**
 * 健康情報APIの認証情報をダイジェストだけで管理する。
 *
 * @version 1.0.0
 */
public interface HealthApiKeyMapper {

    /**
     * 未削除の利用者の現在の認証世代でキーを発行する。
     *
     * @param userId
     *     利用者ID
     * @param digest
     *     キーのダイジェスト
     * @param external
     *     外部用ならtrue、登録専用ならfalse
     * @param workoutAllowed
     *     本人が運動記録の操作を許可した場合のみtrue
     * @param nutritionAllowed
     *     本人が栄養情報の操作を許可した場合のみtrue
     * @return 登録件数
     */
    int insert(@Param("userId") long userId, @Param("digest") byte[] digest,
            @Param("external") boolean external, @Param("workoutAllowed") boolean workoutAllowed,
            @Param("nutritionAllowed") boolean nutritionAllowed);

    /**
     * 運動操作が許可された外部キーだけを照合対象とする。
     *
     * @param userId
     *     本人の利用者ID
     * @return キーのダイジェスト。許可なしならnull
     */
    String findWorkoutDigest(@Param("userId") long userId);

    /**
     * 栄養操作を許可した本人の外部キーだけを照合する。
     *
     * @param userId
     *     本人の利用者ID
     * @return キーのダイジェスト。許可なしならnull
     */
    String findNutritionDigest(@Param("userId") long userId);

    /**
     * 有効な外部キーのダイジェストを取得する。
     *
     * @param userId
     *     利用者ID
     * @return ダイジェストの16進表現。未発行または無効ならnull
     */
    String findExternalDigest(@Param("userId") long userId);

    /**
     * 本人の外部キーを失効させる。
     *
     * @param userId
     *     本人の利用者ID
     * @return 失効件数
     */
    int revokeExternal(@Param("userId") long userId);

    /**
     * 登録専用の一時キーを一度だけ消費する。
     *
     * @param userId
     *     登録対象の利用者ID
     * @param digest
     *     提示されたキーのダイジェスト
     * @return 消費件数。無効なら0
     */
    int consumeRegistration(@Param("userId") long userId, @Param("digest") byte[] digest);

    /**
     * 通信失敗で未使用のまま期限を過ぎたキー等を少量ずつ回収する。
     *
     * @return 削除件数
     */
    int deleteExpired();
}
