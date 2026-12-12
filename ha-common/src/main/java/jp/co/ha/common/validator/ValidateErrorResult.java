package jp.co.ha.common.validator;

import java.util.List;

import jp.co.ha.common.util.CollectionUtil;

/**
 * 妥当性チェック結果保持クラス
 *
 * @version 1.0.0
 */
public class ValidateErrorResult {

    /** 検出順を維持し、変更できない形で保持するエラー一覧。 */
    private final List<ValidateError> errorList;

    /**
     * 検証結果のエラー一覧を保持する。
     *
     * @param errorList
     *     返却順に並べたエラー一覧
     */
    public ValidateErrorResult(List<ValidateError> errorList) {
        this.errorList = List.copyOf(errorList);
    }

    /**
     * エラー情報を保持しているか返す
     *
     * @return エラー情報はある場合true, それ以外の場合false
     */
    public boolean hasError() {
        return CollectionUtil.exists(errorList);
    }

    /**
     * エラー情報リストを返す
     *
     * @return 入力検証で検出したエラーの変更不可の一覧
     */
    public List<ValidateError> getErrorList() {
        return errorList;
    }

    /**
     * 妥当性チェックエラーを返す
     *
     * @return 最初に検出した入力検証エラー
     */
    public ValidateError getFirst() {
        return CollectionUtil.getFirst(errorList);
    }

    /**
     * 妥当性チェックエラー
     *
     * @version 1.0.0
     * @param name
     *     フィールド名
     * @param message
     *     エラーメッセージ
     * @param value
     *     値
     */
    public static record ValidateError(String name, String message, String value) {
    }

}
