package jp.co.ha.db.entity;

import java.time.LocalDate;

/**
 * 実績の登録・更新に使う親行。
 *
 * @version 1.0.0
 */
public class Workout {

    /** 運動実績ID */
    private Long workoutId;
    /** 認証済みの利用者ID */
    private final long seqUserId;
    /** 実施日 */
    private final LocalDate date;
    /** 任意のメモ */
    private final String memo;

    /**
     * 所有者と登録内容を保持する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param date
     *     実施日
     * @param memo
     *     任意のメモ
     */
    public Workout(long seqUserId, LocalDate date, String memo) {
        this.seqUserId = seqUserId;
        this.date = date;
        this.memo = memo;
    }

    /**
     * 運動実績IDを返す。
     *
     * @return 運動実績ID
     */
    public Long getWorkoutId() {
        return workoutId;
    }

    /**
     * 認証済みの利用者IDを返す。
     *
     * @return 認証済みの利用者ID
     */
    public long getSeqUserId() {
        return seqUserId;
    }

    /**
     * 実施日を返す。
     *
     * @return 実施日
     */
    public LocalDate getDate() {
        return date;
    }

    /**
     * 任意のメモを返す。
     *
     * @return 任意のメモ
     */
    public String getMemo() {
        return memo;
    }

    /**
     * 採番値または更新対象を設定する。
     *
     * @param workoutId
     *     運動実績ID
     */
    public void setWorkoutId(Long workoutId) {
        this.workoutId = workoutId;
    }
}
