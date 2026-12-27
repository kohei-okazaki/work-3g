package jp.co.ha.business.api.healthinfoapp.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.web.form.BaseApiResponse;

/**
 * 運動・食品・食事・栄養の利用判定や入力検証の失敗を公開用のメッセージで返す。
 *
 * @version 1.0.0
 */
public final class InvalidRequestResponse extends BaseAppApiResponse implements BaseApiResponse {

    /**
     * 認証情報や入力値を含めずにエラーを返す。
     *
     * @param detail
     *     操作に応じた固定メッセージ
     * @param reason
     *     食品を再選択する理由。その他のエラーではnull
     */
    public InvalidRequestResponse(String detail, String reason) {
        setResultType(ResultType.FAILURE);
        setErrorInfo(new ValidationError(detail, reason));
    }

    /**
     * 食品の再選択が必要な場合に理由を追加する。
     *
     * @version 1.0.0
     */
    public static class ValidationError extends ErrorInfo {

        /** 公開可能な再選択の理由 */
        private final String reason;

        /**
         * 入力エラーの公開項目を設定する。
         *
         * @param detail
         *     操作に応じた固定メッセージ
         * @param reason
         *     理由を省略する場合はnull
         */
        ValidationError(String detail, String reason) {
            setOuterErrorCode(CommonErrorCode.VALIDATE_ERROR.getOuterErrorCode());
            setDetail(detail);
            this.reason = reason;
        }

        /**
         * 再選択が必要な場合の理由を返す。
         *
         * @return 再選択の理由。その他の場合はnull
         */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        public String getReason() {
            return reason;
        }
    }
}
