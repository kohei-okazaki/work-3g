package jp.co.ha.dashboard.user.service;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.healthinfo.service.HealthApiKeyService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;

/**
 * 外部キーの発行・失効の結果を表示用に変換する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserApiKeyService {

    /** 本人確認と外部キーの管理 */
    private final HealthApiKeyService healthApiKeyService;

    /**
     * キー管理の業務処理を受け取る。
     *
     * @param healthApiKeyService
     *     本人確認と外部キーの管理
     */
    DashboardUserApiKeyService(HealthApiKeyService healthApiKeyService) {
        this.healthApiKeyService = healthApiKeyService;
    }

    /**
     * 発行・失効結果を今回の応答に設定する。
     *
     * @param principal
     *     ログイン本人
     * @param currentPassword
     *     本人確認用の入力
     * @param operation
     *     選択した操作
     * @param model
     *     操作結果の表示先
     */
    public void update(DashboardAuthInfo principal, String currentPassword, String operation, Model model) {
        long seqUserId = principal.getSeqUserId();
        long version = principal.getRecoveryVersion();
        boolean success = false;
        boolean both = "issueWithWorkoutAndNutrition".equals(operation);
        boolean workoutAllowed = both || "issueWithWorkout".equals(operation);
        boolean nutritionAllowed = both || "issueWithNutrition".equals(operation);
        if ("issue".equals(operation) || workoutAllowed || nutritionAllowed) {
            var issued = healthApiKeyService.issueExternal(seqUserId, version, currentPassword,
                    workoutAllowed, nutritionAllowed);
            issued.ifPresent(key -> model.addAttribute("issuedKey", key));
            success = issued.isPresent();
        } else if ("revoke".equals(operation)) {
            success = healthApiKeyService.revokeExternal(seqUserId, version, currentPassword);
        }
        model.addAttribute("success", success);
    }
}
