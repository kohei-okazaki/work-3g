package jp.co.ha.root.base;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.web.form.JsonEntity;
import jp.co.ha.root.type.RootApiResult;
import jp.co.ha.root.type.RootApiResult.RootApiResultSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * RootAPI基底レスポンスクラス
 *
 * @version 1.0.0
 */
public abstract class BaseRootApiResponse extends JsonEntity {

    /** 処理結果 */
    @JsonProperty("result")
    @JsonSerialize(using = RootApiResultSerializer.class)
    private RootApiResult rootApiResult;
    /** エラー情報 */
    @JsonProperty("errors")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ErrorData> errorList;
    /** ページング */
    @JsonProperty("paging")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private PagingView paging;

    /**
     * 管理者 API のエラー応答に含める個別のメッセージを保持する。
     *
     * @version 1.0.0
     */
    public static class ErrorData extends JsonEntity {

        /** エラーの理由を呼び出し元に伝える文言 */
        @JsonProperty("message")
        private String message;

        /**
         * エラーの理由を呼び出し元に伝える文言を返す。
         *
         * @return エラー応答に含めるメッセージ
         */
        public String getMessage() {
            return message;
        }

        /**
         * エラー応答に含める文言を設定する。
         *
         * @param message
         *     エラーの理由を伝える文言
         */
        public void setMessage(String message) {
            this.message = message;
        }

    }

    /**
     * 処理結果を返す
     *
     * @return 処理結果
     */
    public RootApiResult getRootApiResult() {
        return rootApiResult;
    }

    /**
     * 処理結果を設定する
     *
     * @param rootApiResult
     *     処理結果
     */
    public void setRootApiResult(RootApiResult rootApiResult) {
        this.rootApiResult = rootApiResult;
    }

    /**
     * エラー情報リストを返す
     *
     * @return エラー情報リスト
     */
    public List<ErrorData> getErrorList() {
        return errorList;
    }

    /**
     * エラー情報リストを設定する
     *
     * @param errorList
     *     エラー情報リスト
     */
    public void setErrorList(List<ErrorData> errorList) {
        this.errorList = errorList;
    }

    /**
     * エラー情報を追加する
     *
     * @param error
     *     エラー情報
     */
    public void addError(ErrorData error) {
        if (CollectionUtil.isEmpty(errorList)) {
            errorList = new ArrayList<>();
        }
        errorList.add(error);
    }

    /**
     * ページングを返す
     *
     * @return 一覧系の応答に付加するページ情報
     */
    public PagingView getPaging() {
        return paging;
    }

    /**
     * ページングを設定する
     *
     * @param paging
     *     ページング
     */
    public void setPaging(PagingView paging) {
        this.paging = paging;
    }

}
