package jp.co.ha.dashboard.healthinfo.service;

import java.util.List;

import org.springframework.ui.Model;

import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvDownloadModel;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 健康情報入力画面サービスインターフェース
 *
 * @version 1.0.0
 */
public interface HealthInfoService {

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
     * CSVモデルリストに変換する
     *
     * @param healthInfoList
     *     健康情報リスト
     * @return CSVモデルリスト
     */
    List<HealthInfoCsvDownloadModel> toModelList(List<HealthInfo> healthInfoList);

    /**
     * 健康情報を登録する
     *
     * @param dto
     *     健康情報DTO
     * @param seqUserId
     *     ユーザID
     * @return 登録 ID と計算済みの健康情報を含む API の応答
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

    /**
     * CSV設定情報を取得する
     *
     * @param entity
     *     健康情報ファイル設定
     * @return 利用者のファイル設定を反映した CSV 出力設定
     * @throws BaseException
     *     登録結果の CSV 出力設定を構築できない場合
     */
    CsvDownloadOptions getCsvDownloadOptions(HealthInfoFileSetting entity) throws BaseException;

}
