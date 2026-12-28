package jp.co.ha.root.contents.api.service;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.api.service.ApiLogSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.root.contents.api.response.ApiLogListApiResponse;
import jp.co.ha.root.contents.api.response.ApiLogListApiResponse.ApiLog;

/**
 * API通信ログサービス
 * 
 * @version 1.0.0
 */
@Service
public class ApiLogListApiService {

    /** ページ条件に合う API 通信ログと総件数を取得するサービス */
    private final ApiLogSearchService apiLogSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param apiLogSearchService
     *     ページ条件に合う API 通信ログと総件数を取得するサービス
     */
    public ApiLogListApiService(ApiLogSearchService apiLogSearchService) {
        this.apiLogSearchService = apiLogSearchService;
    }

    /**
     * API通信ログリストを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return API通信ログリスト
     * @throws IllegalStateException
     *     HTTPステータスが範囲外の場合
     */
    public List<ApiLog> getApiLogList(Pageable pageable) {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("SEQ_API_LOG_ID", DESC)
                .pageable(pageable)
                .build();

        return apiLogSearchService
                .findAll(selectOption)
                .stream()
                .map(e -> {
                    // 運用概要から遷移したときも、499・599 などの独自コードを数値のまま表示する。
                    Integer status = e.getHttpStatus();
                    if (status != null && (status < 100 || status > 599)) {
                        throw new IllegalStateException("HTTPステータスが範囲外です。");
                    }
                    ApiLogListApiResponse.ApiLog response = new ApiLogListApiResponse.ApiLog();
                    BeanUtil.copy(e, response);
                    return response;
                }).collect(Collectors.toList());
    }

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return API 通信ログ一覧の総件数とページ情報
     */
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "apidata?page",
                apiLogSearchService.countBySeqApiLogId(null));
    }

}
