package jp.co.ha.db.entity;

/**
 * 本人専用の運動種目の登録行。
 *
 * @version 1.0.0
 */
public class ExerciseMt {

    /** 運動種目ID */
    private Long exerciseId;
    /** 認証済みの利用者ID */
    private final long seqUserId;
    /** 運動分類コード */
    private final String category;
    /** 器具を含む種目名 */
    private final String name;
    /** 筋トレの対象部位。他は未指定 */
    private final String bodyPart;
    /** 記録方法 */
    private final String recordType;

    /**
     * 所有者と登録内容を保持する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param category
     *     運動分類コード
     * @param name
     *     器具を含む種目名
     * @param bodyPart
     *     筋トレの対象部位。他は未指定
     * @param recordType
     *     記録方法
     */
    public ExerciseMt(long seqUserId, String category, String name, String bodyPart, String recordType) {
        this.seqUserId = seqUserId;
        this.category = category;
        this.name = name;
        this.bodyPart = bodyPart;
        this.recordType = recordType;
    }

    /**
     * 運動種目IDを返す。
     *
     * @return 運動種目ID
     */
    public Long getExerciseId() {
        return exerciseId;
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
     * 運動分類コードを返す。
     *
     * @return 運動分類コード
     */
    public String getCategory() {
        return category;
    }

    /**
     * 器具を含む種目名を返す。
     *
     * @return 器具を含む種目名
     */
    public String getName() {
        return name;
    }

    /**
     * 筋トレの対象部位。他は未指定を返す。
     *
     * @return 筋トレの対象部位。他は未指定
     */
    public String getBodyPart() {
        return bodyPart;
    }

    /**
     * 記録方法を返す。
     *
     * @return 記録方法
     */
    public String getRecordType() {
        return recordType;
    }

    /**
     * 採番値または更新対象を設定する。
     *
     * @param exerciseId
     *     運動種目ID
     */
    public void setExerciseId(Long exerciseId) {
        this.exerciseId = exerciseId;
    }
}
