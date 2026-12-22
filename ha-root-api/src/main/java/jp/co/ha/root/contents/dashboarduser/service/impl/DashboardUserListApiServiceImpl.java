package jp.co.ha.root.contents.dashboarduser.service.impl;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;
import static jp.co.ha.common.type.CommonFlag.FALSE;
import static jp.co.ha.common.type.CommonFlag.TRUE;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.dashboarduser.service.DashboardUserListService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.root.contents.dashboarduser.response.DashboardUserListApiResponse.DashboardUserResponse;
import jp.co.ha.root.contents.dashboarduser.service.DashboardUserListApiService;

/**
 * 一般利用者情報検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserListApiServiceImpl implements DashboardUserListApiService {

    /** 一覧の表示対象となる一般利用者と総件数を検索するサービス */
    private final DashboardUserListService dashboardUserListService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserListService
     *     一覧の表示対象となる一般利用者と総件数を検索するサービス
     */
    public DashboardUserListApiServiceImpl(DashboardUserListService dashboardUserListService) {
        this.dashboardUserListService = dashboardUserListService;
    }

    @Override
    public List<DashboardUserResponse> getDashboardUsers(Pageable pageable) {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("SEQ_USER_ID", DESC)
                .pageable(pageable)
                .build();

        return dashboardUserListService
                .findAll(selectOption).stream()
                .map(dashboardUser -> {
                    DashboardUserResponse dashboardUserResponse = new DashboardUserResponse();
                    BeanUtil.copy(dashboardUser, dashboardUserResponse);
                    dashboardUserResponse.setDeleteFlag(
                            dashboardUser.isDeleteFlag() ? TRUE.getValue() : FALSE.getValue());
                    dashboardUserResponse.setHeaderFlag(
                            dashboardUser.isHeaderFlag() ? TRUE.getValue() : FALSE.getValue());
                    dashboardUserResponse.setFooterFlag(
                            dashboardUser.isFooterFlag() ? TRUE.getValue() : FALSE.getValue());
                    dashboardUserResponse.setMaskFlag(
                            dashboardUser.isMaskFlag() ? TRUE.getValue() : FALSE.getValue());
                    dashboardUserResponse.setEnclosureCharFlag(
                            dashboardUser.isEnclosureCharFlag() ? TRUE.getValue() : FALSE.getValue());
                    return dashboardUserResponse;
                }).collect(Collectors.toList());
    }

    @Override
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "dashboard_user?page",
                dashboardUserListService.count());
    }

}
