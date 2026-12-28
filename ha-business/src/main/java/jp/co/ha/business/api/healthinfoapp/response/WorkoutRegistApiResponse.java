package jp.co.ha.business.api.healthinfoapp.response;

/**
 * 運動記録登録の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class WorkoutRegistApiResponse extends DataApiResponse<Long> {

    /**
     * 運動記録登録の処理結果を設定するための応答を作る。
     */
    public WorkoutRegistApiResponse() {
    }

    /**
     * 運動記録登録の正常応答を作る。
     *
     * @param data
     *     登録した運動実績ID
     */
    public WorkoutRegistApiResponse(long data) {
        super(data);
    }
}
