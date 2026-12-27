package jp.co.ha.root.contents.dashboarduser.service;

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

/**
 * 管理サイトに表示するダッシュボード利用者の一覧を組み立てる。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserListApiService {

    /** 一覧の表示対象となる一般利用者と総件数を検索するサービス */
    private final DashboardUserListService dashboardUserListService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserListService
     *     一覧の表示対象となる一般利用者と総件数を検索するサービス
     */
    public DashboardUserListApiService(DashboardUserListService dashboardUserListService) {
        this.dashboardUserListService = dashboardUserListService;
    }

    /**
     * 指定されたページのダッシュボード利用者を取得する。
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 一般利用者情報リスト
     */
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

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 一般利用者一覧の総件数とページ情報
     */
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "dashboard_user?page",
                dashboardUserListService.count());
    }

}
