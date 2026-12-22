package jp.co.ha.root.contents.dashboarduser.service;

import java.util.List;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.util.PagingView;
import jp.co.ha.root.contents.dashboarduser.response.DashboardUserListApiResponse.DashboardUserResponse;

/**
 * 管理サイトに表示するダッシュボード利用者の一覧を組み立てる。
 *
 * @version 1.0.0
 */
public interface DashboardUserListApiService {

    /**
     * 指定されたページのダッシュボード利用者を取得する。
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 一般利用者情報リスト
     */
    List<DashboardUserResponse> getDashboardUsers(Pageable pageable);

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 一般利用者一覧の総件数とページ情報
     */
    PagingView getPagingView(Pageable pageable);
}
