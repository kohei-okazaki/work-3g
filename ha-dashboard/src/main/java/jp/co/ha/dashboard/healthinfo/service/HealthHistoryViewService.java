package jp.co.ha.dashboard.healthinfo.service;

import java.util.List;
import java.util.Optional;

import org.springframework.ui.Model;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoForm;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 照会と登録画面の出力対象の取得。
 *
 * @version 1.0.0
 */
public interface HealthHistoryViewService {

    /**
     * 前回の登録を取得する。
     *
     * @param id
     *     利用者 ID
     * @return 前回の登録
     */
    Optional<HealthInfo> latest(Long id);

    /**
     * 本人の登録結果を取得する。
     *
     * @param recordId
     *     健康情報 ID
     * @param id
     *     利用者 ID
     * @return 出力対象
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    List<HealthInfo> forDownload(Long recordId, Long id) throws BaseException;

    /**
     * 出力設定を取得する。
     *
     * @param id
     *     利用者 ID
     * @return 出力設定
     */
    HealthInfoFileSetting settings(Long id);

    /**
     * 前回の登録と比較し、登録結果の所有者を確認してから完了メールを送る。
     *
     * @param healthInfoForm
     *     確認済みの入力
     * @param seqUserId
     *     認証済みの利用者 ID
     * @param model
     *     完了画面
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void complete(HealthInfoForm healthInfoForm, Long seqUserId, Model model) throws BaseException;
}
