package jp.co.ha.dashboard.workout.service;

import java.time.LocalDate;
import org.springframework.ui.Model;

/**
 * 認証後の運動画面の入出力を扱う。
 *
 * @version 1.0.0
 */
public interface WorkoutDashboardService {

    /**
     * 履歴と種目の候補を用意する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param exerciseId
     *     運動種目ID
     * @param page
     *     先頭を 0 とするページ番号
     * @param model
     *     表示用データ
     */
    void history(long userId, Long exerciseId, int page, Model model);

    /**
     * 新規・編集・再利用の初期値を設定する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param training
     *     筋トレから入力を開始する場合はtrue
     * @param editId
     *     編集する実績ID。新規時は未指定
     * @param copyId
     *     再利用元のID。新規時は未指定
     * @param model
     *     表示用データ
     */
    void form(long userId, boolean training, Long editId, Long copyId, Model model);

    /**
     * 所有者を限定して実績と種目名を表示する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     * @param model
     *     表示用データ
     */
    void detail(long userId, long id, Model model);

    /**
     * 選択した種目の直近の実施内容だけを取得する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param exerciseId
     *     運動種目ID
     * @return 前回の実施日と明細を含むJSON
     */
    String previous(long userId, Long exerciseId);

    /**
     * 本人の新規登録または編集を共通業務層に依頼する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param editId
     *     編集する実績ID。新規時は未指定
     * @param body
     *     入力したJSON本文
     * @return 保存した実績ID
     */
    long save(long userId, Long editId, byte[] body);

    /**
     * 本人専用の種目を追加する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param body
     *     入力したJSON本文
     * @return 追加した種目ID
     */
    long addExercise(long userId, byte[] body);

    /**
     * 本人の実績を履歴から削除する。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     */
    void delete(long userId, long id);

    /**
     * 集計結果を用意し、表示する種目を一つに絞る。
     *
     * @param userId
     *     認証済みの利用者ID
     * @param from
     *     初日
     * @param to
     *     末日
     * @param exerciseId
     *     運動種目ID
     * @param model
     *     表示用データ
     */
    void analysis(long userId, LocalDate from, LocalDate to, Long exerciseId, Model model);
}
