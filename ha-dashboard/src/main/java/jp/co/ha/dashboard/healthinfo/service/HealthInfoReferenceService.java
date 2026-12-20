package jp.co.ha.dashboard.healthinfo.service;

import java.util.List;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.data.domain.Pageable;
import org.springframework.ui.Model;
import org.springframework.web.servlet.View;

import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoReferenceForm;

/**
 * 健康情報照会画面サービスインターフェース
 *
 * @version 1.0.0
 */
public interface HealthInfoReferenceService {

    /**
     * 検索条件を作成し、本人の一覧とページ情報、グラフを画面に設定する。
     *
     * @param form
     *     検証済みの検索フォーム
     * @param seqUserId
     *     認証済みのユーザID
     * @param page
     *     表示するページ
     * @param model
     *     照会画面の表示先
     * @return ダウンロード時にも使用する検索条件
     * @throws BaseException
     *     健康情報を照会できない場合
     */
    HealthInfoReferenceDto refer(HealthInfoReferenceForm form, Long seqUserId, String page,
            Model model) throws BaseException;

    /**
     * 本人の健康情報を Excel 出力用のビューに変換する。
     *
     * @param referDto
     *     画面で確認した検索条件
     * @param seqUserId
     *     認証済みのユーザID
     * @return Excel ダウンロード用のビュー
     * @throws BaseException
     *     対象の取得または Excel の出力準備に失敗した場合
     */
    View excelDownload(HealthInfoReferenceDto referDto, Long seqUserId) throws BaseException;

    /**
     * 本人の健康情報を CSV 形式で出力する。
     *
     * @param referDto
     *     画面で確認した検索条件
     * @param seqUserId
     *     認証済みのユーザID
     * @param response
     *     CSV の出力先
     * @throws BaseException
     *     出力対象の取得または CSV の出力に失敗した場合
     */
    void csvDownload(HealthInfoReferenceDto referDto, Long seqUserId, HttpServletResponse response)
            throws BaseException;

    /**
     * 健康情報IDまたは健康情報作成日時の範囲で絞り込み、本人の健康情報の件数を取得する。
     *
     * @param dto
     *     健康情報照会DTO
     * @param seqUserId
     *     ユーザID
     * @return 検索条件に一致する健康情報の件数
     * @throws BaseException
     *     検索条件に該当する健康情報の件数を取得できない場合
     */
    long getCount(HealthInfoReferenceDto dto, Long seqUserId)
            throws BaseException;

    /**
     * 利用者の健康情報を検索し、登録日時を画面表示用の形式に整形する。
     *
     * @param dto
     *     健康情報照会DTO
     * @param seqUserId
     *     ユーザID
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 照会画面に表示する健康情報のリスト
     * @throws BaseException
     *     指定条件で健康情報を検索できない場合
     */
    List<HealthInfoReferenceDto> getHealthInfoResponseList(HealthInfoReferenceDto dto,
            Long seqUserId, Pageable pageable) throws BaseException;
}
