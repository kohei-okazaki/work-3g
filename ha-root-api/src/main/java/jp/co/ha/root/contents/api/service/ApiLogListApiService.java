package jp.co.ha.root.contents.api.service;

import java.util.List;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.util.PagingView;
import jp.co.ha.root.contents.api.response.ApiLogListApiResponse.ApiLog;

/**
 * API通信ログサービスインターフェース
 * 
 * @version 1.0.0
 */
public interface ApiLogListApiService {

    /**
     * API通信ログリストを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return API通信ログリスト
     */
    List<ApiLog> getApiLogList(Pageable pageable);

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return API 通信ログ一覧の総件数とページ情報
     */
    PagingView getPagingView(Pageable pageable);
}
