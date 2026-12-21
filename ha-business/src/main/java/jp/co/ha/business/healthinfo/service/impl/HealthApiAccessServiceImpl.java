package jp.co.ha.business.healthinfo.service.impl;

import static jp.co.ha.business.exception.ApiErrorCode.API_EXEC_ERROR;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_ILLEGAL;

import org.springframework.stereotype.Service;

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.user.service.DashboardUserAccountService;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 利用者の状態と APIキーによる利用判定の実装。
 *
 * @version 1.0.0
 */
@Service
public class HealthApiAccessServiceImpl implements HealthApiAccessService {

    /** API 利用可能なアカウントの検索 */
    private final DashboardUserAccountService dashboardUserAccountService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserAccountService
     *     API 利用可能なアカウントの検索
     */
    public HealthApiAccessServiceImpl(DashboardUserAccountService dashboardUserAccountService) {
        this.dashboardUserAccountService = dashboardUserAccountService;
    }

    @Override
    public void checkApiUse(Long seqUserId, String apiKey) throws BaseException {

        // 未削除かつパスワード有効期限内のユーザ情報取得
        DashboardUserInfo user = dashboardUserAccountService.findApiUsableById(seqUserId)
                .orElseThrow(() -> new BusinessException(ACCOUNT_ILLEGAL,
                        "ユーザ情報が存在しません seqUserId:%s".formatted(seqUserId)));

        if (!user.getApiKey().equals(apiKey)) {
            throw new ApiException(API_EXEC_ERROR,
                    "このユーザはAPIを実行できません。seq_user_id=%s".formatted(seqUserId));
        }
    }
}
