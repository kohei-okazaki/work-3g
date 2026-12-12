package jp.co.ha.dashboard.healthinfo.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.*;
import static jp.co.ha.dashboard.view.DashboardView.*;

import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jp.co.ha.business.dto.HealthInfoRefDetailDto;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.type.RegexType;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoRefDetailService;

/**
 * 健康管理_健康情報照会詳細画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("healthinforeference")
public class HeathInfoRefDetailController implements BaseWebController {

    /** 健康情報の所有者を照合するために利用者 ID を取得するコンポーネント */
    private final SessionComponent sessionComponent;
    /** ログイン済みの利用者に属する健康情報の詳細を取得するサービス */
    private final HealthInfoRefDetailService detailService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param sessionComponent
     *     健康情報の所有者を照合するために利用者 ID を取得するコンポーネント
     * @param detailService
     *     ログイン済みの利用者に属する健康情報の詳細を取得するサービス
     */
    HeathInfoRefDetailController(SessionComponent sessionComponent,
            HealthInfoRefDetailService detailService) {
        this.sessionComponent = sessionComponent;
        this.detailService = detailService;
    }

    /**
     * 詳細画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @param seqHealthInfoId
     *     健康情報ID
     * @param request
     *     利用者のセッション情報を取得する HTTP リクエスト
     * @return 指定した健康情報の詳細または取得できなかった旨を表示するビュー
     * @throws BaseException
     *     詳細リクエストの健康情報 ID が入力条件を満たさない場合
     * @throws SystemException
     *     健康情報 ID が未指定か、半角数字以外を含む場合
     * @throws NumberFormatException
     *     健康情報 ID が {@code long} 型で扱える範囲を超える場合
     */
    @GetMapping("/detail")
    public String detail(Model model,
            @RequestParam(name = "seqHealthInfoId", required = false) Optional<String> seqHealthInfoId,
            HttpServletRequest request) throws BaseException {

        // 健康情報ID
        String healthInfoId = seqHealthInfoId.orElseThrow(
                () -> new SystemException(ILLEGAL_ACCESS_ERROR,
                        "リクエスト情報が不正です. 健康情報ID=" + seqHealthInfoId));
        if (!RegexType.HALF_NUMBER.is(healthInfoId)) {
            // 数値以外の場合
            throw new SystemException(ILLEGAL_ACCESS_ERROR,
                    "健康情報IDが数字以外です. 健康情報ID=" + healthInfoId);
        }

        // sessionよりユーザID取得
        Long seqUserId = sessionComponent
                .getValue(request.getSession(), "seqUserId", Long.class).get();

        HealthInfoRefDetailDto dto = new HealthInfoRefDetailDto();
        dto.setSeqHealthInfoId(Long.parseLong(healthInfoId));
        dto.setSeqUserId(seqUserId);

        // 詳細情報
        Optional<HealthInfoRefDetailDto> detail = detailService
                .getHealthInfoRefDetailDto(dto);

        if (detail.isPresent()) {
            model.addAttribute("detail", detail.get());
        } else {
            model.addAttribute("errorMessage", "健康情報IDの指定が不正なため、健康情報がありません。");
        }
        return getView(model, HEALTH_INFO_REF_DETAIL);
    }

}
