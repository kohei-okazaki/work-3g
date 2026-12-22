package jp.co.ha.business.api.healthinfoapp.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.type.BaseEnum;
import jp.co.ha.common.web.form.BaseForm;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * RestAPIの基底レスポンスクラス
 *
 * @version 1.0.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class BaseAppApiResponse implements BaseForm {

    /** API結果コード */
    @JsonSerialize(using = ResultTypeSerializer.class)
    @JsonProperty(value = "result")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private ResultType resultType = ResultType.SUCCESS;
    /** エラー情報 */
    @JsonProperty("error")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private ErrorInfo errorInfo;
    /** 一般利用者情報 */
    @JsonProperty("user")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private DashboardUserResponse dashboardUserResponse;

    /**
     * APIの結果コードの列挙
     *
     * @version 1.0.0
     */
    public static enum ResultType implements BaseEnum {

        /** APIが正常に処理を完了したことを示す結果コード */
        SUCCESS("0", "成功"),
        /** APIの処理が失敗したことを示す結果コード */
        FAILURE("1", "失敗");

        /** コード値 */
        private String value;
        /** メッセージ */
        private String message;

        /**
         * 健康管理APIの結果コードと結果に対応するメッセージを保持する。
         *
         * @param value
         *     健康管理APIの処理結果コード
         * @param message
         *     メッセージ
         */
        private ResultType(String value, String message) {
            this.value = value;
            this.message = message;
        }

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * メッセージを返す
         *
         * @return APIの結果コードに対応するメッセージ
         */
        public String getMessage() {
            return this.message;
        }

        /**
         * 指定された結果コードから健康管理APIの処理結果を検索する。
         *
         * @param value
         *     検索する結果コード
         * @return 一致する健康管理APIの処理結果。未定義のコードの場合は {@code null}
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         */
        public static ResultType of(String value) {
            return BaseEnum.of(ResultType.class, value);
        }

    }

    /**
     * JSONのAPIの結果コードのシリアライズクラス
     *
     * @version 1.0.0
     */
    public static class ResultTypeSerializer extends ValueSerializer<ResultType> {

        @Override
        public void serialize(ResultType resultType, JsonGenerator gen,
                SerializationContext serializers) {
            if (resultType == null) {
                gen.writeNull();
            } else {
                gen.writeString(resultType.getValue());
            }
        }
    }

    /**
     * APIレスポンスの共通情報-error
     *
     * @version 1.0.0
     */
    public static class ErrorInfo {

        /** 外部エラーコード */
        @JsonProperty(value = "code")
        private String outerErrorCode;
        /** 詳細 */
        @JsonProperty(value = "detail")
        private String detail;

        /**
         * 外部エラーコードを返す
         *
         * @return 応答で外部に公開するエラーコード
         */
        public String getOuterErrorCode() {
            return outerErrorCode;
        }

        /**
         * 外部エラーコードを設定する
         *
         * @param outerErrorCode
         *     外部エラーコード
         */
        public void setOuterErrorCode(String outerErrorCode) {
            this.outerErrorCode = outerErrorCode;
        }

        /**
         * 詳細を返す
         *
         * @return 結果コードを補足する詳細情報
         */
        public String getDetail() {
            return detail;
        }

        /**
         * 詳細を設定する
         *
         * @param detail
         *     詳細
         */
        public void setDetail(String detail) {
            this.detail = detail;
        }

    }

    /**
     * 健康情報の所有者を示す一般利用者情報。
     *
     * @param seqUserId
     *     一般利用者ID
     * @version 1.0.0
     */
    public record DashboardUserResponse(@JsonProperty("seq_user_id") Long seqUserId) {
    }

    /**
     * API結果コードを返す
     *
     * @return 健康管理APIの成功または失敗を表す結果コード
     */
    public ResultType getResultType() {
        return resultType;
    }

    /**
     * API結果コードを設定する
     *
     * @param resultType
     *     API結果コード
     */
    public void setResultType(ResultType resultType) {
        this.resultType = resultType;
    }

    /**
     * APIレスポンスの共通情報-errorを返す
     *
     * @return 外部向けのエラーコードと詳細
     */
    public ErrorInfo getErrorInfo() {
        return errorInfo;
    }

    /**
     * APIレスポンスの共通情報-errorを設定する
     *
     * @param errorInfo
     *     エラー情報
     */
    public void setErrorInfo(ErrorInfo errorInfo) {
        this.errorInfo = errorInfo;
    }

    /**
     * API応答の一般利用者情報を返す
     *
     * @return 応答に含まれる一般利用者情報
     */
    public DashboardUserResponse getDashboardUserResponse() {
        return dashboardUserResponse;
    }

    /**
     * API応答の一般利用者情報を設定する
     *
     * @param dashboardUserResponse
     *     一般利用者情報
     */
    public void setDashboardUserResponse(DashboardUserResponse dashboardUserResponse) {
        this.dashboardUserResponse = dashboardUserResponse;
    }

}
