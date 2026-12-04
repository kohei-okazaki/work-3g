package jp.co.ha.business.api.node.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.type.BaseEnum;

/**
 * 基底NodeAPIレスポンス
 *
 * @version 1.0.0
 */
public abstract class BaseNodeApiResponse {

    /** 処理結果 */
    @JsonProperty("result")
    private Result result;
    /** 処理詳細 */
    @JsonProperty("detail")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String detail;

    /**
     * 処理結果の列挙
     *
     * @version 1.0.0
     */
    public static enum Result implements BaseEnum {

        /** 成功 */
        SUCCESS("0"),
        /** 失敗 */
        FAILURE("1");

        /** 計算APIの処理結果コード */
        private String value;

        /**
         * 計算APIの結果コードをレスポンスとの照合に使えるよう保持する。
         *
         * @param value
         *     計算APIの処理結果コード
         */
        private Result(String value) {
            this.value = value;
        }

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * 指定された結果コードから計算APIの処理結果を検索する。
         *
         * @param value
         *     検索する結果コード
         * @return 一致する計算APIの処理結果。未定義のコードの場合は {@code null}
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         */
        public static Result of(String value) {
            return BaseEnum.of(Result.class, value);
        }

    }

    /**
     * 処理結果を返す
     *
     * @return APIの成功または失敗を表す結果コード
     */
    public Result getResult() {
        return result;
    }

    /**
     * 処理結果を設定する
     *
     * @param result
     *     処理結果
     */
    public void setResult(Result result) {
        this.result = result;
    }

    /**
     * 処理詳細を返す
     *
     * @return 結果コードを補足する詳細情報
     */
    public String getDetail() {
        return detail;
    }

    /**
     * 処理詳細を設定する
     *
     * @param detail
     *     処理詳細
     */
    public void setDetail(String detail) {
        this.detail = detail;
    }

}
