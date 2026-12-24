package jp.co.ha.api.workout.service;

import jp.co.ha.common.exception.BaseException;

/**
 * 外部キーの確認と運動 API の入出力を担う。
 *
 * @version 1.0.0
 */
public interface WorkoutApiService {

    /**
     * 選択可能な種目を返す。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    String exercises(long userId, String apiKey) throws BaseException;

    /**
     * 所有者を固定して独自種目を追加する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param body
     *     運動または種目の JSON 本文
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    String addExercise(long userId, String apiKey, byte[] body) throws BaseException;

    /**
     * 全種目を検証して実績を登録する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param body
     *     運動または種目の JSON 本文
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    String register(long userId, String apiKey, byte[] body) throws BaseException;

    /**
     * 本人の実績と明細を一括置換する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @param body
     *     運動または種目の JSON 本文
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    String update(long userId, String apiKey, long id, byte[] body) throws BaseException;

    /**
     * 本人の実績を論理削除する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    String delete(long userId, String apiKey, long id) throws BaseException;

    /**
     * 種目を指定した場合は該当する実績に絞り込む。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param exerciseId
     *     運動種目ID
     * @param page
     *     先頭を 0 とするページ番号
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    String history(long userId, String apiKey, Long exerciseId, int page) throws BaseException;

    /**
     * 編集・再利用できる単位で実績を復元する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param apiKey
     *     外部APIキー
     * @param id
     *     対象の実績ID
     * @return 結果区分と処理結果を含むJSON
     * @throws BaseException
     *     運動操作の利用判定に失敗した場合
     */
    String detail(long userId, String apiKey, long id) throws BaseException;
}
