package jp.co.ha.business.api.healthinfoapp.response;

/**
 * 運動種目登録の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class ExerciseRegistApiResponse extends DataApiResponse<Long> {

    /**
     * 運動種目登録の処理結果を設定するための応答を作る。
     */
    public ExerciseRegistApiResponse() {
    }

    /**
     * 運動種目登録の正常応答を作る。
     *
     * @param data
     *     追加した運動種目ID
     */
    public ExerciseRegistApiResponse(long data) {
        super(data);
    }
}
