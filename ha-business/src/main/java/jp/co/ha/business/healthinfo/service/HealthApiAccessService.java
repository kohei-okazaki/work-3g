package jp.co.ha.business.healthinfo.service;

import static jp.co.ha.business.exception.ApiErrorCode.API_EXEC_ERROR;
import static jp.co.ha.business.exception.DashboardErrorCode.DASHBOARD_USER_ILLEGAL;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.function.LongFunction;

import org.springframework.stereotype.Service;

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.mapper.HealthApiKeyMapper;

/**
 * 利用者の状態と APIキーによる利用判定。
 *
 * @version 1.0.0
 */
@Service
public class HealthApiAccessService {

    /** API 利用可能な一般利用者の検索 */
    private final DashboardUserService dashboardUserService;
    /** 有効なキーの照合と消費 */
    private final HealthApiKeyMapper healthApiKeyMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserService
     *     API 利用可能な一般利用者の検索
     * @param healthApiKeyMapper
     *     APIキーの照合と消費
     */
    HealthApiAccessService(DashboardUserService dashboardUserService,
            HealthApiKeyMapper healthApiKeyMapper) {
        this.healthApiKeyMapper = healthApiKeyMapper;
        this.dashboardUserService = dashboardUserService;
    }

    /**
     * API の利用可否を検証する。
     *
     * @param seqUserId
     *     ユーザID
     * @param apiKey
     *     提示された APIキー
     * @param registration
     *     登録処理だけ一時キーの消費を許可する
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public void checkApiUse(Long seqUserId, String apiKey, boolean registration) throws BaseException {
        check(seqUserId, apiKey, registration, healthApiKeyMapper::findExternalDigest);
    }

    /**
     * 運動操作を許可した本人の外部キーを照合する。
     *
     * @param seqUserId
     *     所有者
     * @param apiKey
     *     外部キー
     * @throws BaseException
     *     利用不可の場合
     */
    public void checkWorkoutUse(Long seqUserId, String apiKey) throws BaseException {
        check(seqUserId, apiKey, false, healthApiKeyMapper::findWorkoutDigest);
    }

    /**
     * 栄養操作を許可した本人の外部キーを照合する。一時キーは消費しない。
     *
     * @param seqUserId
     *     所有者
     * @param apiKey
     *     外部キー
     * @throws BaseException
     *     利用不可の場合
     */
    public void checkNutritionUse(Long seqUserId, String apiKey) throws BaseException {
        check(seqUserId, apiKey, false, healthApiKeyMapper::findNutritionDigest);
    }

    /**
     * 利用者の状態と、対象操作に有効なキーを照合する。
     *
     * @param seqUserId
     *     所有者
     * @param apiKey
     *     提示されたキー
     * @param registration
     *     健康情報の登録に限り一時キーを消費する
     * @param lookup
     *     要求された操作の許可を条件に外部キーを取得する処理
     * @throws BaseException
     *     利用不可の場合
     */
    private void check(Long seqUserId, String apiKey, boolean registration, LongFunction<String> lookup)
            throws BaseException {

        // 未削除かつパスワード有効期限内のユーザ情報取得
        dashboardUserService.findApiUsableById(seqUserId)
                .orElseThrow(() -> new BusinessException(DASHBOARD_USER_ILLEGAL,
                        "ユーザ情報が存在しません seqUserId:%s".formatted(seqUserId)));

        if (apiKey != null && apiKey.matches("[0-9a-f]{64}")) {
            byte[] digest = HealthApiKeyDigest.of(apiKey);
            String stored = lookup.apply(seqUserId);
            if (stored != null && MessageDigest.isEqual(HexFormat.of().parseHex(stored), digest)) {
                return;
            }
            if (registration && healthApiKeyMapper.consumeRegistration(seqUserId, digest) == 1) {
                return;
            }
        }
        throw new ApiException(API_EXEC_ERROR,
                "このユーザはAPIを実行できません。seq_user_id=%s".formatted(seqUserId));
    }
}
