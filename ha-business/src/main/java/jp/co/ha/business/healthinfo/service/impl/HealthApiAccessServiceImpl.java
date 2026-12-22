package jp.co.ha.business.healthinfo.service.impl;

import static jp.co.ha.business.exception.ApiErrorCode.API_EXEC_ERROR;
import static jp.co.ha.business.exception.DashboardErrorCode.DASHBOARD_USER_ILLEGAL;

import java.security.MessageDigest;
import java.util.HexFormat;

import org.springframework.stereotype.Service;

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.mapper.HealthApiKeyMapper;

/**
 * 利用者の状態と APIキーによる利用判定の実装。
 *
 * @version 1.0.0
 */
@Service
public class HealthApiAccessServiceImpl implements HealthApiAccessService {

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
    HealthApiAccessServiceImpl(DashboardUserService dashboardUserService,
            HealthApiKeyMapper healthApiKeyMapper) {
        this.healthApiKeyMapper = healthApiKeyMapper;
        this.dashboardUserService = dashboardUserService;
    }

    @Override
    public void checkApiUse(Long seqUserId, String apiKey, boolean registration) throws BaseException {

        // 未削除かつパスワード有効期限内のユーザ情報取得
        dashboardUserService.findApiUsableById(seqUserId)
                .orElseThrow(() -> new BusinessException(DASHBOARD_USER_ILLEGAL,
                        "ユーザ情報が存在しません seqUserId:%s".formatted(seqUserId)));

        if (apiKey != null && apiKey.matches("[0-9a-f]{64}")) {
            byte[] digest = HealthApiKeyDigest.of(apiKey);
            String stored = healthApiKeyMapper.findExternalDigest(seqUserId);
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
