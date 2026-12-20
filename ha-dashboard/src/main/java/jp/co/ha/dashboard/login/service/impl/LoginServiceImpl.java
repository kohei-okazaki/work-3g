package jp.co.ha.dashboard.login.service.impl;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.login.service.LoginOverviewService;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoGraphModel;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoGraphService;
import jp.co.ha.dashboard.login.service.LoginService;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * ログイン後の健康情報とグラフの表示の実装。
 *
 * @version 1.0.0
 */
@Service
public class LoginServiceImpl implements LoginService {

    /** 目標と登録状況の取得 */
    private final LoginOverviewService loginOverviewService;
    /** 健康情報グラフ */
    private final HealthInfoGraphService healthInfoGraphService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param loginOverviewService
     *     目標と登録状況の取得
     * @param healthInfoGraphService
     *     健康情報グラフ
     */
    LoginServiceImpl(LoginOverviewService loginOverviewService,
            HealthInfoGraphService healthInfoGraphService) {
        this.loginOverviewService = loginOverviewService;
        this.healthInfoGraphService = healthInfoGraphService;
    }

    @Override
    public void populate(Long seqUserId, Model model) {
        List<HealthInfo> recent = loginOverviewService.latest(seqUserId);
        UserHealthGoal goal = loginOverviewService.goal(seqUserId);
        model.addAttribute("goalWeight", goal.getWeight());
        if (CollectionUtil.isEmpty(recent)) {
            model.addAttribute("latestHealthInfoNotExistMessage", "健康情報が未登録です。");
        } else {
            HealthInfo latest = recent.getFirst();
            model.addAttribute("latest", latest);
            model.addAttribute("goalDiff", loginOverviewService.difference(goal.getWeight(), latest.getWeight()));
            if (recent.size() > 1) {
                BigDecimal previous = recent.get(1).getWeight();
                BigDecimal diff = loginOverviewService.difference(previous, latest.getWeight()).abs();
                model.addAttribute("diff", diff.signum() == 0 ? 0 : diff.stripTrailingZeros().toPlainString());
                model.addAttribute("status", loginOverviewService.status(latest.getWeight(), previous).getValue());
            }
        }
        putGraph(model, seqUserId);
        if (loginOverviewService.needsNotice(seqUserId)) {
            model.addAttribute("needNotice", "Y");
        }
    }

    /**
     * 健康情報グラフをModelに追加
     *
     * @param model
     *     計測結果の推移グラフを表示するトップ画面のモデル
     * @param seqUserId
     *     ユーザID
     */
    private void putGraph(Model model, Long seqUserId) {

        // 健康情報グラフを作成
        healthInfoGraphService.putGraph(model, () -> {

            // 健康情報を健康情報作成日時の降順で先頭10件を検索し、健康情報IDの昇順に並べ替え
            HealthInfoGraphModel graphModel = new HealthInfoGraphModel();
            loginOverviewService.graph(seqUserId).stream()
                    .sorted((o1, o2) -> o1.getSeqHealthInfoId()
                            .compareTo(o2.getSeqHealthInfoId()))
                    .forEach(e -> {
                        graphModel.addHealthInfoRegDate(e.getHealthInfoRegDate(),
                                YYYYMMDDHHMMSS);
                        graphModel.addWeight(e.getWeight());
                        graphModel.addBmi(e.getBmi());
                        graphModel.addStandardWeight(e.getStandardWeight());
                    });

            return graphModel;
        });
    }
}
