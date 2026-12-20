package jp.co.ha.dashboard.healthinfo.service.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.business.healthinfo.service.HealthHistoryService;
import jp.co.ha.business.healthinfo.validator.HealthSubmissionValidator;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoForm;
import jp.co.ha.dashboard.healthinfo.service.HealthHistoryViewService;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoService;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 照会と登録画面の出力対象の取得の実装。
 *
 * @version 1.0.0
 */
@Service
public class HealthHistoryViewServiceImpl implements HealthHistoryViewService {

    /** 本人の登録履歴 */
    private final HealthHistoryService history;
    /** 健康情報登録と通知 */
    private final HealthInfoService healthInfoService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param history
     *     本人の登録履歴
     * @param healthInfoService
     *     健康情報登録と通知
     */
    HealthHistoryViewServiceImpl(HealthHistoryService history,
            HealthInfoService healthInfoService) {
        this.history = history;
        this.healthInfoService = healthInfoService;
    }

    @Override
    public Optional<HealthInfo> latest(Long id) {
        return history.latest(id);
    }

    @Override
    public List<HealthInfo> forDownload(Long recordId, Long id) throws BaseException {
        return history.forDownload(recordId, id);
    }

    @Override
    public HealthInfoFileSetting settings(Long id) {
        return history.settings(id);
    }

    @Override
    public void complete(HealthInfoForm healthInfoForm, Long seqUserId, Model model) throws BaseException {
        HealthInfoDto dto = new HealthInfoDto(healthInfoForm.getHeight(),
                healthInfoForm.getWeight());

        Optional<HealthInfo> lastHealthInfo = history.latest(seqUserId);
        boolean isFirstReg = lastHealthInfo.isEmpty();
        model.addAttribute("isFirstReg", isFirstReg);

        lastHealthInfo.ifPresent(
                healthInfo -> healthInfoService.addModel(model, dto, healthInfo));

        // 健康情報登録処理を行う
        HealthInfoRegistApiResponse apiResponse = healthInfoService.regist(dto,
                seqUserId);

        HealthSubmissionValidator.verifyOwner(apiResponse, seqUserId);
        healthInfoService.sendHealthInfoMail(apiResponse);

        var registered = apiResponse.getHealthInfo();
        healthInfoForm.setSeqHealthInfoId(registered.getSeqHealthInfoId());
        healthInfoForm.setHeight(registered.getHeight());
        healthInfoForm.setWeight(registered.getWeight());
        healthInfoForm.setBmi(registered.getBmi());
        healthInfoForm.setStandardWeight(registered.getStandardWeight());
        model.addAttribute("healthInfo", healthInfoForm);
    }
}
