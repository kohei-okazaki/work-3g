package jp.co.ha.root.contents.appuser.service.impl;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;
import static jp.co.ha.common.type.CommonFlag.FALSE;
import static jp.co.ha.common.type.CommonFlag.TRUE;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.appuser.service.DashboardUserListService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.root.contents.appuser.response.AppUserListApiResponse;
import jp.co.ha.root.contents.appuser.response.AppUserListApiResponse.AccountResponse;
import jp.co.ha.root.contents.appuser.service.AppUserListApiService;

/**
 * ユーザ情報検索サービス実装クラス
 * 
 * @version 1.0.0
 */
@Service
public class AppUserListApiServiceImpl implements AppUserListApiService {

    /** 一覧の表示対象となるアプリ利用者と総件数を検索するサービス */
    private final DashboardUserListService dashboardUserListService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserListService
     *     一覧の表示対象となるアプリ利用者と総件数を検索するサービス
     */
    public AppUserListApiServiceImpl(DashboardUserListService dashboardUserListService) {
        this.dashboardUserListService = dashboardUserListService;
    }

    @Override
    public List<AccountResponse> getDashboardUsers(Pageable pageable) {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("SEQ_USER_ID", DESC)
                .pageable(pageable)
                .build();

        List<AppUserListApiResponse.AccountResponse> list = dashboardUserListService
                .findAll(selectOption).stream()
                .map(e -> {
                    AppUserListApiResponse.AccountResponse response = new AppUserListApiResponse.AccountResponse();
                    BeanUtil.copy(e, response);
                    response.setDeleteFlag(
                            e.isDeleteFlag() ? TRUE.getValue() : FALSE.getValue());
                    response.setHeaderFlag(
                            e.isHeaderFlag() ? TRUE.getValue() : FALSE.getValue());
                    response.setFooterFlag(
                            e.isFooterFlag() ? TRUE.getValue() : FALSE.getValue());
                    response.setMaskFlag(
                            e.isMaskFlag() ? TRUE.getValue() : FALSE.getValue());
                    response.setEnclosureCharFlag(
                            e.isEnclosureCharFlag() ? TRUE.getValue() : FALSE.getValue());
                    return response;
                }).collect(Collectors.toList());

        return list;
    }

    @Override
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "account?page",
                dashboardUserListService.count());
    }

}
