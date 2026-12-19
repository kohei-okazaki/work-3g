package jp.co.ha.dashboard.healthinfo.service;

import java.util.List;

import jp.co.ha.business.io.file.csv.model.HealthInfoCsvUploadModel;
import jp.co.ha.common.exception.BaseException;

/**
 * 健康情報ファイル入力画面サービスインターフェース
 *
 * @version 1.0.0
 */
public interface HealthInfoFileRegistService {

    /**
     * 健康情報登録APIの行ごとの応答を集計した一括登録結果。
     *
     * @param successCount
     *     登録に成功した行数
     * @param failureCount
     *     登録に失敗した行数
     * @version 1.0.0
     */
    record RegistrationResult(int successCount, int failureCount) {

        /**
         * 全件の登録に成功したか判定する。
         *
         * @return 失敗した行がない場合はtrue
         */
        public boolean allSucceeded() {
            return failureCount == 0;
        }
    }

    /**
     * 健康情報CSVアップロードモデルリストに不正なデータが含まれていないかチェックを行う
     *
     * @param modelList
     *     健康情報CSVアップロードモデルリスト
     * @param seqUserId
     *     ユーザID
     * @throws BaseException
     *     CSV の利用者 ID がログイン中の利用者と一致しないか、入力値が項目の制約に違反している場合
     */
    void formatCheck(List<HealthInfoCsvUploadModel> modelList, Long seqUserId)
            throws BaseException;

    /**
     * 指定されたモデルリストの登録処理を行う
     *
     * @param modelList
     *     健康情報CSVアップロードモデルリスト
     * @param seqUserId
     *     ユーザID
     * @return 登録に成功した行数と失敗した行数
     * @throws BaseException
     *     健康情報登録 API の呼び出しまたは通信ログの処理に失敗した場合
     */
    RegistrationResult regist(List<HealthInfoCsvUploadModel> modelList, Long seqUserId)
            throws BaseException;

}
