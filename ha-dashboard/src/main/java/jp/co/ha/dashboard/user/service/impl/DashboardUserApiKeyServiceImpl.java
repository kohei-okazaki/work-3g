package jp.co.ha.dashboard.user.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.healthinfo.service.HealthApiKeyService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.user.service.DashboardUserApiKeyService;

/**
 * 外部キーの発行・失効の結果を表示用に変換する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserApiKeyServiceImpl implements DashboardUserApiKeyService {

    /** 本人確認と外部キーの管理 */
    private final HealthApiKeyService healthApiKeyService;

    /**
     * キー管理の業務処理を受け取る。
     *
     * @param healthApiKeyService
     *     本人確認と外部キーの管理
     */
    DashboardUserApiKeyServiceImpl(HealthApiKeyService healthApiKeyService) {
        this.healthApiKeyService = healthApiKeyService;
    }

    @Override
    public void update(DashboardAuthInfo principal, String currentPassword, String operation, Model model) {
        long userId = principal.getSeqUserId();
        long version = principal.getRecoveryVersion();
        boolean success = false;
        boolean workoutAllowed = "issueWithWorkout".equals(operation);
        if ("issue".equals(operation) || workoutAllowed) {
            var issued = healthApiKeyService.issueExternal(userId, version, currentPassword, workoutAllowed);
            issued.ifPresent(key -> model.addAttribute("issuedKey", key));
            success = issued.isPresent();
        } else if ("revoke".equals(operation)) {
            success = healthApiKeyService.revokeExternal(userId, version, currentPassword);
        }
        model.addAttribute("success", success);
    }
}
