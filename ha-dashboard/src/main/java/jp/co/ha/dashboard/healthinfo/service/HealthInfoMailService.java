package jp.co.ha.dashboard.healthinfo.service;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDD_NOSEP;

import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.aws.AwsSesComponent.MailTemplateKey;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.DateTimeUtil;

/**
 * 健康情報メールサービス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoMailService {

    /** 登録確認メールの宛先となる利用者情報を取得するコンポーネント */
    private final DashboardUserService dashboardUserService;
    /** 健康情報の登録結果をメールで送信するためのコンポーネント */
    private final AwsSesComponent ses;
    /** 登録確認メールに含めるダッシュボードの URL を供給する設定 */
    private final HealthInfoProperties properties;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserService
     *     登録確認メールの宛先となる利用者情報を取得するコンポーネント
     * @param ses
     *     健康情報の登録結果をメールで送信するためのコンポーネント
     * @param properties
     *     登録確認メールに含めるダッシュボードの URL を供給する設定
     */
    public HealthInfoMailService(DashboardUserService dashboardUserService, AwsSesComponent ses,
            HealthInfoProperties properties) {
        this.dashboardUserService = dashboardUserService;
        this.ses = ses;
        this.properties = properties;
    }

    /**
     * 健康情報登録確認メールを送信する
     *
     * @param apiResponse
     *     健康情報登録APIレスポンス
     * @throws BaseException
     *     メール送信に失敗した場合
     */
    public void sendHealthInfoMail(HealthInfoRegistApiResponse apiResponse)
            throws BaseException {

        // 公開ドメインの準備前は空のリンクをメールに載せない。
        if (properties.healthInfoDashboardUrl().isBlank()) {
            return;
        }
        Long seqUserId = apiResponse.getDashboardUserResponse().seqUserId();
        String to = dashboardUserService.findById(seqUserId).get().getMailAddress();
        String titleText = "健康情報登録完了メール"
                + DateTimeUtil.toString(DateTimeUtil.getSysDate(), YYYYMMDD_NOSEP);
        Map<String, String> bodyMap = new HashMap<>();
        bodyMap.put("seqUserId", seqUserId.toString());
        bodyMap.put("seqHealthInfoId",
                apiResponse.getHealthInfo().getSeqHealthInfoId().toString());
        bodyMap.put("height", apiResponse.getHealthInfo().getHeight() + "cm");
        bodyMap.put("weight", apiResponse.getHealthInfo().getWeight() + "kg");
        bodyMap.put("bmi", apiResponse.getHealthInfo().getBmi().toString());
        bodyMap.put("standardWeight",
                apiResponse.getHealthInfo().getStandardWeight() + "kg");
        bodyMap.put("healthInfoRegDate",
                DateTimeUtil.toString(apiResponse.getHealthInfo().getHealthInfoRegDate(),
                        YYYYMMDDHHMMSS));
        bodyMap.put("url", properties.healthInfoDashboardUrl());

        ses.sendMail(to, titleText, MailTemplateKey.HEALTHINFO_REGIST_TEMPLATE,
                bodyMap);

    }
}
