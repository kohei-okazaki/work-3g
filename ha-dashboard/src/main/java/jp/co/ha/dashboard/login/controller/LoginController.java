package jp.co.ha.dashboard.login.controller;

import static jp.co.ha.business.healthInfo.type.HealthInfoStatus.*;
import static jp.co.ha.common.db.SelectOption.SortType.*;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.*;
import static jp.co.ha.dashboard.view.DashboardView.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

import jp.co.ha.business.component.annotation.NonAuth;
import jp.co.ha.business.db.crud.read.HealthInfoSearchService;
import jp.co.ha.business.db.crud.read.UserHealthGoalSelectService;
import jp.co.ha.business.healthInfo.HealthInfoGraphModel;
import jp.co.ha.business.healthInfo.service.HealthInfoGraphService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationFailureHandler;
import jp.co.ha.dashboard.login.form.LoginForm;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * 健康管理_ログイン画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
public class LoginController implements BaseWebController {

    /** セッションキー：ユーザID */
    private static final String SESSION_KEY_SEQ_USER_ID = "seqUserId";
    /** トップ画面のグラフに表示する最新 10 件の検索条件 */
    private static final SelectOption SELECT_OPTION = new SelectOptionBuilder()
            .orderBy("HEALTH_INFO_REG_DATE", DESC).limit(10).build();
    /** 最新の測定値と前回との差を表示するための最新 2 件の検索条件 */
    private static final SelectOption SELECT_OPTION_LATEST = new SelectOptionBuilder()
            .orderBy("HEALTH_INFO_REG_DATE", DESC).limit(2).build();

    /** ログイン済みの利用者 ID をセッションから読み出すコンポーネント */
    private final SessionComponent sessionComponent;
    /** ログイン済みの利用者の測定履歴を新しい順に取得するサービス */
    private final HealthInfoSearchService healthInfoSearchService;
    /** トップ画面に表示する利用者の健康目標を取得するサービス */
    private final UserHealthGoalSelectService userHealthGoalSelectService;
    /** 測定履歴をグラフの表示用データに変換するサービス */
    private final HealthInfoGraphService healthInfoGraphService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param sessionComponent
     *     ログイン済みの利用者 ID をセッションから読み出すコンポーネント
     * @param healthInfoSearchService
     *     ログイン済みの利用者の測定履歴を新しい順に取得するサービス
     * @param userHealthGoalSelectService
     *     トップ画面に表示する利用者の健康目標を取得するサービス
     * @param healthInfoGraphService
     *     測定履歴をグラフの表示用データに変換するサービス
     */
    LoginController(SessionComponent sessionComponent,
            HealthInfoSearchService healthInfoSearchService,
            UserHealthGoalSelectService userHealthGoalSelectService,
            HealthInfoGraphService healthInfoGraphService) {
        this.sessionComponent = sessionComponent;
        this.healthInfoSearchService = healthInfoSearchService;
        this.userHealthGoalSelectService = userHealthGoalSelectService;
        this.healthInfoGraphService = healthInfoGraphService;
    }

    /**
     * Formを返す
     *
     * @return メールアドレスとパスワードを入力するログインフォーム
     */
    @ModelAttribute("loginForm")
    public LoginForm setUpForm() {
        return new LoginForm();
    }

    /**
     * ログイン画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @param request
     *     セッションに保存されたログインエラーを取得する HTTP リクエスト
     * @return ログイン画面
     */
    @NonAuth
    @GetMapping("login")
    public String index(Model model, HttpServletRequest request) {

        model.addAttribute("isLogout", request.getParameter("isLogout"));
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object errorMessage = session.getAttribute(
                    DashboardAuthenticationFailureHandler.LOGIN_ERROR_MESSAGE_KEY);
            if (errorMessage != null) {
                model.addAttribute("errorMessage", errorMessage);
                session.removeAttribute(
                        DashboardAuthenticationFailureHandler.LOGIN_ERROR_MESSAGE_KEY);
            }
        }

        return getView(LOGIN);
    }

    /**
     * TOP画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @param request
     *     利用者のセッション情報を取得する HTTP リクエスト
     * @return TOP画面
     */
    @GetMapping("/top")
    public String top(Model model, HttpServletRequest request) {
        Optional<Long> nullableSeqUserId = sessionComponent
                .getValue(request.getSession(), SESSION_KEY_SEQ_USER_ID, Long.class);
        if (!nullableSeqUserId.isPresent()) {
            return getView(LOGIN);
        }
        Long seqUserId = nullableSeqUserId.get();

        List<HealthInfo> list = getLastestHealthInfoList(seqUserId);
        HealthInfo latest = getLastesthealthInfo(list);
        HealthInfo previous = getPreviousHealthInfo(list);

        // 最新健康情報設定
        setLatestHealthInfo(model, latest, previous);

        // 目標健康情報設定
        setGoalHealthInfo(model, latest, seqUserId);

        // 健康情報グラフ作成
        putGraph(model, seqUserId);

        // 健康情報通知設定
        setHealthInfoRegistNotice(model, seqUserId);

        return getView(model, TOP);
    }

    /**
     * 健康情報リストを返す
     *
     * @param seqUserId
     *     ユーザID
     * @return 健康情報リスト
     */
    private List<HealthInfo> getLastestHealthInfoList(Long seqUserId) {
        return getLatestHealthInfoList(seqUserId);
    }

    /**
     * 最新の健康情報を取得
     *
     * @param list
     *     健康情報リスト
     * @return 登録日の降順で先頭にある健康情報。リストが空の場合は {@code null}
     */
    private HealthInfo getLastesthealthInfo(List<HealthInfo> list) {
        if (CollectionUtil.isEmpty(list)) {
            return null;
        }
        return list.getFirst();
    }

    /**
     * 最新より1件過去の健康情報を取得
     *
     * @param list
     *     健康情報リスト
     * @return 登録日の降順で 2 件目の健康情報。リストに 2 件ない場合は {@code null}
     */
    private HealthInfo getPreviousHealthInfo(List<HealthInfo> list) {
        if (CollectionUtil.isEmpty(list) || list.size() < 2) {
            return null;
        }
        return list.get(1);
    }

    /**
     * 最新の健康情報をModelへ設定する<br>
     * 健康情報が未登録の場合、未登録用のデータをModelへ設定する
     *
     * @param model
     *     直近の計測結果と差分を表示するトップ画面のモデル
     * @param latest
     *     最新の健康情報
     * @param previous
     *     最新より1件過去の健康情報
     */
    private void setLatestHealthInfo(Model model, HealthInfo latest,
            HealthInfo previous) {

        if (latest == null) {
            // 最新健康情報と最新の1つ過去の健康情報が登録されていない場合
            model.addAttribute("latestHealthInfoNotExistMessage", "健康情報が未登録です。");

        } else if (previous == null) {
            // 最新健康情報のみ登録されている場合
            model.addAttribute("latest", latest);

        } else {

            model.addAttribute("latest", latest);

            BigDecimal latestWeight = latest.getWeight();
            BigDecimal previousWeight = previous.getWeight();

            int compare = latestWeight.compareTo(previousWeight);
            BigDecimal diff = null;
            switch (compare) {
            case -1:
                // latest < previous：減少
                diff = previousWeight.subtract(latestWeight);
                model.addAttribute("diff", diff.stripTrailingZeros().toPlainString());
                model.addAttribute("status", DOWN.getValue());
                break;
            case 1:
                // latest > previous：増加
                diff = latestWeight.subtract(previousWeight);
                model.addAttribute("diff", diff.stripTrailingZeros().toPlainString());
                model.addAttribute("status", INCREASE.getValue());
                break;
            default:
                model.addAttribute("diff", 0);
                model.addAttribute("status", EVEN.getValue());
                break;
            }
        }
    }

    /**
     * 健康情報目標情報をModelへ設定する
     *
     * @param model
     *     目標体重と最新の計測結果との差分を表示するトップ画面のモデル
     * @param latest
     *     最新の健康情報
     * @param seqUserId
     *     ユーザID
     */
    private void setGoalHealthInfo(Model model, HealthInfo latest, Long seqUserId) {

        // ユーザ健康目標情報
        UserHealthGoal goal = userHealthGoalSelectService
                .findEnableById(seqUserId).get();
        model.addAttribute("goalWeight", goal.getWeight());

        if (latest != null) {
            // 健康情報の登録が0件の場合

            model.addAttribute("goalDiff",
                    goal.getWeight().subtract(latest.getWeight()));
        }
    }

    /**
     * 最新の健康情報を取得する<br>
     * <ul>
     * <li>最新の健康情報</li>
     * <li>最新の1件過去の健康情報</li>
     * </ul>
     *
     * @param seqUserId
     *     ユーザID
     * @return 健康情報
     */
    private List<HealthInfo> getLatestHealthInfoList(Long seqUserId) {
        return healthInfoSearchService.findBySeqUserId(seqUserId,
                SELECT_OPTION_LATEST);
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

            // 健康情報を健康情報登録日時の降順で先頭10件を検索し、健康情報IDの昇順に並べ替え
            HealthInfoGraphModel graphModel = new HealthInfoGraphModel();
            healthInfoSearchService
                    .findBySeqUserId(seqUserId, SELECT_OPTION).stream()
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

    /**
     * 健康情報が当日未登録通知設定
     *
     * @param model
     *     当日の健康情報登録を促す通知を設定するトップ画面のモデル
     * @param seqUserId
     *     ユーザID
     */
    private void setHealthInfoRegistNotice(Model model, Long seqUserId) {

        // システム日時
        LocalDateTime sysdate = DateTimeUtil.getSysDate();

        long count = healthInfoSearchService
                .countBySeqUserIdBetweenHealthInfoRegDate(seqUserId,
                        DateTimeUtil.getStartDay(sysdate),
                        DateTimeUtil.getEndDay(sysdate));

        if (count == 0) {
            // 通知設定
            model.addAttribute("needNotice", "Y");
        }
    }
}
