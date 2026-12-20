package jp.co.ha.dashboard.healthinfo.service;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.ui.Model;
import org.springframework.web.servlet.View;

import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoForm;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 健康情報入力画面サービスインターフェース
 *
 * @version 1.0.0
 */
public interface HealthInfoRegistService {

    /**
     * 前回の登録と比較し、登録結果の所有者を確認してから完了メールを送る。
     *
     * @param healthInfoForm
     *     確認済みの入力
     * @param seqUserId
     *     認証済みのユーザID
     * @param model
     *     完了画面
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void complete(HealthInfoForm healthInfoForm, Long seqUserId, Model model) throws BaseException;

    /**
     * 本人の健康情報を Excel 出力用のビューに変換する。
     *
     * @param seqHealthInfoId
     *     確認済みの登録結果の健康情報ID
     * @param seqUserId
     *     認証済みのユーザID
     * @return Excel ダウンロード用のビュー
     * @throws BaseException
     *     対象の取得または Excel の出力準備に失敗した場合
     */
    View excelDownload(Long seqHealthInfoId, Long seqUserId) throws BaseException;

    /**
     * 本人の健康情報を CSV 形式で出力する。
     *
     * @param seqHealthInfoId
     *     確認済みの登録結果の健康情報ID
     * @param seqUserId
     *     認証済みのユーザID
     * @param response
     *     CSV の出力先
     * @throws BaseException
     *     出力対象の取得または CSV の出力に失敗した場合
     */
    void csvDownload(Long seqHealthInfoId, Long seqUserId, HttpServletResponse response)
            throws BaseException;

    /**
     * Modelに表示用のメッセージを追加する
     *
     * @param model
     *     前回と今回の体重の差分を表示する登録画面のモデル
     * @param dto
     *     健康情報DTO
     * @param lastHealthInfo
     *     最後に登録した健康情報
     */
    void addModel(Model model, HealthInfoDto dto, HealthInfo lastHealthInfo);

    /**
     * 健康情報を登録する
     *
     * @param dto
     *     健康情報DTO
     * @param seqUserId
     *     ユーザID
     * @return 健康情報IDと計算済みの健康情報を含む API の応答
     * @throws BaseException
     *     健康情報登録 API が登録に失敗した場合、または通信ログを処理できない場合
     */
    HealthInfoRegistApiResponse regist(HealthInfoDto dto, Long seqUserId)
            throws BaseException;

    /**
     * 健康情報登録確認メールを送信する
     *
     * @param apiResponse
     *     健康情報登録APIレスポンス
     * @throws BaseException
     *     メール送信に失敗した場合
     */
    void sendHealthInfoMail(HealthInfoRegistApiResponse apiResponse) throws BaseException;
}
