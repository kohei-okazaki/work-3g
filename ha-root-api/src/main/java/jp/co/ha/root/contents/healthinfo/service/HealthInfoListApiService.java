package jp.co.ha.root.contents.healthinfo.service;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.healthinfo.service.AdminHealthQueryService;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.root.contents.healthinfo.response.HealthInfoListApiResponse.HealthInfoResponse;
import jp.co.ha.root.contents.healthinfo.response.HealthInfoListApiResponse;

/**
 * 健康情報サービス
 * 
 * @version 1.0.0
 */
@Service
public class HealthInfoListApiService {

    /** 判定区分付きの健康情報と一覧の総件数を取得するサービス */
    private final AdminHealthQueryService adminHealthQueryService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param adminHealthQueryService
     *     判定区分付きの健康情報と一覧の総件数を取得するサービス
     */
    public HealthInfoListApiService(AdminHealthQueryService adminHealthQueryService) {
        this.adminHealthQueryService = adminHealthQueryService;
    }

    /**
     * 健康情報リストを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 健康情報リスト
     */
    public List<HealthInfoResponse> getHealthInfoList(Pageable pageable) {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("SEQ_HEALTH_INFO_ID", DESC)
                .pageable(pageable)
                .build();

        List<HealthInfoListApiResponse.HealthInfoResponse> list = adminHealthQueryService
                .findHealthInfoDetailList(selectOption).stream().map(e -> {
                    HealthInfoListApiResponse.HealthInfoResponse response = new HealthInfoListApiResponse.HealthInfoResponse();
                    BeanUtil.copy(e, response);
                    response.setBodyFatMass(BodyComposition.fatMass(e.weight(), e.bodyFatPercentage()));
                    response.setLeanBodyMass(BodyComposition.leanMass(e.weight(), e.bodyFatPercentage()));
                    response.setBmiStatus(getBmiStatus(e.overWeightStatus()));
                    return response;
                }).collect(Collectors.toList());

        return list;
    }

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 健康情報一覧の総件数とページ情報
     */
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "healthinfo?page",
                adminHealthQueryService.count());
    }

    /**
     * 肥満度ステータス応答情報を返す
     *
     * @param overWeightStatus
     *     肥満度ステータス
     * @return 肥満度ステータス応答情報
     */
    private HealthInfoListApiResponse.BmiStatus getBmiStatus(String overWeightStatus) {

        HealthInfoListApiResponse.BmiStatus status = new HealthInfoListApiResponse.BmiStatus();
        status.setStatus(overWeightStatus);
        if ("10".equals(overWeightStatus)) {
            status.setMessage("低体重");
        } else if ("11".equals(overWeightStatus)) {
            status.setMessage("普通体重");
        } else if ("12".equals(overWeightStatus)) {
            status.setMessage("肥満(1)");
        } else if ("13".equals(overWeightStatus)) {
            status.setMessage("肥満(2)");
        } else if ("14".equals(overWeightStatus)) {
            status.setMessage("肥満(3)");
        } else if ("15".equals(overWeightStatus)) {
            status.setMessage("肥満(4)");
        }
        return status;
    }

}
