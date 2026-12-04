package jp.co.ha.common.web.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.form.BaseForm;

/**
 * ウィザード型式の基底コントローラ<br>
 * 全てのウィザード形式コントローラクラスはこのクラスを継承すること。
 *
 * @param <F>
 *     対象formクラス
 * @version 1.0.0
 */
public interface BaseWizardController<F extends BaseForm> extends BaseWebController {

    /**
     * 入力画面
     *
     * @param model
     *     画面に受け渡すデータを保持するモデル
     * @param request
     *     現在処理中のHTTPリクエスト
     * @return view名
     * @throws BaseException
     *     基底例外
     */
    String input(Model model, HttpServletRequest request) throws BaseException;

    /**
     * 確認画面
     *
     * @param model
     *     画面に受け渡すデータを保持するモデル
     * @param form
     *     確認画面に表示する入力内容を保持するフォーム
     * @param result
     *     フォームのバインドと検証の結果
     * @param request
     *     現在処理中のHTTPリクエスト
     * @return view名
     * @throws BaseException
     *     基底例外
     */
    String confirm(Model model, @Valid F form, BindingResult result,
            HttpServletRequest request) throws BaseException;

    /**
     * 完了画面
     *
     * @param model
     *     画面に受け渡すデータを保持するモデル
     * @param form
     *     登録時に使用する確認済みの入力内容
     * @param request
     *     現在処理中のHTTPリクエスト
     * @return view名
     * @throws BaseException
     *     基底例外
     */
    String complete(Model model, F form, HttpServletRequest request) throws BaseException;

}
