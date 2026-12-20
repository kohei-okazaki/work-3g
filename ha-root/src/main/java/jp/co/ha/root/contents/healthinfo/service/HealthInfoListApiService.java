package jp.co.ha.root.contents.healthinfo.service;

import java.util.List;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.util.PagingView;
import jp.co.ha.root.contents.healthinfo.response.HealthInfoListApiResponse;

/**
 * 健康情報サービスインターフェース
 * 
 * @version 1.0.0
 */
public interface HealthInfoListApiService {

    /**
     * 健康情報リストを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 健康情報リスト
     */
    List<HealthInfoListApiResponse.HealthInfoResponse> getHealthInfoList(
            Pageable pageable);

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 健康情報一覧の総件数とページ情報
     */
    PagingView getPagingView(Pageable pageable);

}
