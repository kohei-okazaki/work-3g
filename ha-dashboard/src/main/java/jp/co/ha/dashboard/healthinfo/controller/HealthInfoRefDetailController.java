package jp.co.ha.dashboard.healthinfo.controller;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;
import static jp.co.ha.dashboard.view.DashboardView.HEALTH_INFO_REF_DETAIL;

import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jp.co.ha.business.healthinfo.dto.HealthInfoRefDetailDto;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.type.RegexType;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoRefDetailService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;

/**
 * 健康管理_健康情報照会詳細画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("healthinforeference")
public class HealthInfoRefDetailController implements BaseWebController {

    /** ログイン済みの利用者に属する健康情報の詳細を取得するサービス */
    private final HealthInfoRefDetailService healthInfoRefDetailService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoRefDetailService
     *     ログイン済みの利用者に属する健康情報の詳細を取得するサービス
     */
    HealthInfoRefDetailController(HealthInfoRefDetailService healthInfoRefDetailService) {
        this.healthInfoRefDetailService = healthInfoRefDetailService;
    }

    /**
     * 詳細画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @param requestedSeqHealthInfoId
     *     健康情報ID
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @return 指定した健康情報の詳細または取得できなかった旨を表示するビュー
     * @throws BaseException
     *     詳細リクエストの健康情報IDが入力条件を満たさない場合
     * @throws SystemException
     *     健康情報IDが未指定か、半角数字以外を含む場合
     * @throws NumberFormatException
     *     健康情報IDが {@code long} 型で扱える範囲を超える場合
     */
    @GetMapping("/detail")
    public String detail(Model model,
            @RequestParam(name = "seqHealthInfoId", required = false) Optional<String> requestedSeqHealthInfoId,
            HttpServletRequest request) throws BaseException {

        // 健康情報ID
        String seqHealthInfoId = requestedSeqHealthInfoId.orElseThrow(
                () -> new SystemException(ILLEGAL_ACCESS_ERROR,
                        "リクエスト情報が不正です. 健康情報ID=" + requestedSeqHealthInfoId));
        if (!RegexType.HALF_NUMBER.is(seqHealthInfoId)) {
            // 数値以外の場合
            throw new SystemException(ILLEGAL_ACCESS_ERROR,
                    "健康情報IDが数字以外です. 健康情報ID=" + seqHealthInfoId);
        }

        Long seqUserId = DashboardAuthInfo.requireSeqUserId(request);

        HealthInfoRefDetailDto dto = new HealthInfoRefDetailDto();
        dto.setSeqHealthInfoId(Long.parseLong(seqHealthInfoId));
        dto.setSeqUserId(seqUserId);

        // 詳細情報
        Optional<HealthInfoRefDetailDto> detail = healthInfoRefDetailService
                .getHealthInfoRefDetailDto(dto);

        if (detail.isPresent()) {
            model.addAttribute("detail", detail.get());
        } else {
            model.addAttribute("errorMessage", "健康情報IDの指定が不正なため、健康情報がありません。");
        }
        return getView(model, HEALTH_INFO_REF_DETAIL);
    }

}
