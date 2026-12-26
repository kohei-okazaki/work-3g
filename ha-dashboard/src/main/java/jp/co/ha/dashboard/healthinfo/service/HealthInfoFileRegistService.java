package jp.co.ha.dashboard.healthinfo.service;

import java.util.List;

import org.springframework.ui.Model;
import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvUploadModel;

/**
 * 健康情報ファイル入力画面サービスインターフェース
 *
 * @version 1.0.0
 */
public interface HealthInfoFileRegistService {

    /**
     * CSV を検証して一時保存し、確認画面に明細を設定する。
     *
     * @param file
     *     登録用の CSV ファイル
     * @param seqUserId
     *     認証済みのユーザID
     * @param model
     *     確認画面の表示先
     * @return 検証済みのファイル名
     * @throws BaseException
     *     明細の検証または一時保存に失敗した場合
     */
    String confirm(MultipartFile file, Long seqUserId, Model model) throws BaseException;

    /**
     * 確認したファイルを再検証し、全明細を登録する。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @param fileName
     *     確認済みのファイル名
     * @return 明細ごとの登録結果の集計
     * @throws BaseException
     *     確認済みファイルの読込・検証または登録に失敗した場合
     */
    RegistrationResult complete(Long seqUserId, String fileName) throws BaseException;

    /**
     * 確認済みファイル名を保持するセッション属性名を返す。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @return セッション属性名
     */
    String sessionKey(Long seqUserId);

    /**
     * 登録が完了した一時ファイルを削除する。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @param fileName
     *     確認画面で保存したファイル名
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void remove(Long seqUserId, String fileName) throws BaseException;

    /**
     * 健康情報登録APIの行ごとの応答を集計した一括登録結果。
     *
     * @param successCount
     *     登録に成功した行数
     * @param failureCount
     *     登録に失敗した行数
     * @version 1.0.0
     */
    public record RegistrationResult(int successCount, int failureCount) {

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
     *     CSV のユーザIDがログイン中の利用者と一致しないか、入力値が項目の制約に違反している場合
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
