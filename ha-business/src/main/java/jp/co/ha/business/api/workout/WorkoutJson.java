package jp.co.ha.business.api.workout;

import jp.co.ha.business.workout.WorkoutException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/**
 * 運動画面と一般 API の JSON 境界。整数項目の切捨てと所有者などの未定義項目を拒否する。
 *
 * @version 1.0.0
 */
public final class WorkoutJson {

    /** 他の API の変換設定に影響しない運動用の変換器 */
    private static final JsonMapper jsonMapper = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                    DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    /** 変換処理だけを提供する。 */
    private WorkoutJson() {
    }

    /**
     * 本文や例外の入力値を外部に通知せず、形式違反を伝える。
     *
     * @param <T>
     *     入力の型
     * @param body
     *     JSON本文
     * @param type
     *     変換先
     * @return 運動または種目の入力
     * @throws WorkoutException
     *     本文が空または不正な場合
     */
    public static <T> T read(byte[] body, Class<T> type) {
        try {
            T value = jsonMapper.readValue(body, type);
            if (value == null) {
                throw new WorkoutException("記録内容を入力してください。");
            }
            return value;
        } catch (@SuppressWarnings("unused") JacksonException e) {
            throw new WorkoutException("日付、数値、入力項目の形式を確認してください。");
        }
    }

    /**
     * 日付と項目名を共通の形式で返す。
     *
     * @param value
     *     応答内容
     * @return JSON形式の応答
     */
    public static String write(Object value) {
        return jsonMapper.writeValueAsString(value);
    }
}
