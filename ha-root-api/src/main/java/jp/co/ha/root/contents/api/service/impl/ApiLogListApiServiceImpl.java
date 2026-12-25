package jp.co.ha.root.contents.api.service.impl;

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
import jp.co.ha.root.contents.api.service.ApiLogListApiService;

/**
 * API通信ログサービス実装クラス
 * 
 * @version 1.0.0
 */
@Service
public class ApiLogListApiServiceImpl implements ApiLogListApiService {

    /** ページ条件に合う API 通信ログと総件数を取得するサービス */
    private final ApiLogSearchService apiLogSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param apiLogSearchService
     *     ページ条件に合う API 通信ログと総件数を取得するサービス
     */
    public ApiLogListApiServiceImpl(ApiLogSearchService apiLogSearchService) {
        this.apiLogSearchService = apiLogSearchService;
    }

    @Override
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

    @Override
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "apidata?page",
                apiLogSearchService.countBySeqApiLogId(null));
    }

}
