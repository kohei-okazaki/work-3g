package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

import jp.co.ha.common.web.form.BaseApiResponse;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.json.JsonMapper;

/**
 * 運動・食品・食事・栄養の処理結果を共通の結果区分とともに返す。
 *
 * @param <T>
 *     OpenAPIで操作ごとに定義したdataの型
 * @version 1.0.0
 */
public abstract class DataApiResponse<T> extends BaseAppApiResponse implements BaseApiResponse {

    /** 操作ごとの公開データ */
    private T data;

    /**
     * API Serviceが業務処理後にデータを設定するための応答を作る。
     */
    DataApiResponse() {
    }

    /**
     * データを伴う正常応答を作る。
     *
     * @param data
     *     操作ごとの公開データ
     */
    DataApiResponse(T data) {
        this.data = data;
    }

    /**
     * 操作ごとの公開データを返す。
     *
     * @return 処理結果
     */
    @JsonSerialize(using = DataSerializer.class)
    public T getData() {
        return Objects.requireNonNull(data);
    }

    /**
     * 正常応答に必須の公開データを設定する。
     *
     * @param data
     *     操作ごとの処理結果
     */
    public void setData(T data) {
        this.data = Objects.requireNonNull(data);
    }

    /**
     * data配下の業務DTOもスネークケースで出力し、他のAPIや入力の変換設定を維持する。
     *
     * @version 1.0.0
     */
    public static class DataSerializer extends ValueSerializer<Object> {

        /** 応答全体の書き込み完了はSpring MVCに委ねる。 */
        private static final JsonMapper jsonMapper = JsonMapper.builder()
                .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .disable(SerializationFeature.FLUSH_AFTER_WRITE_VALUE)
                .build();

        @Override
        public void serialize(Object data, JsonGenerator generator, SerializationContext context) {
            jsonMapper.writeValue(generator, data);
        }
    }
}
