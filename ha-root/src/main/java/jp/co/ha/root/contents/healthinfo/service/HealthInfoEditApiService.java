package jp.co.ha.root.contents.healthinfo.service;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoEditApiRequest;

/**
 * 管理 API の編集リクエストの変換。
 *
 * @version 1.0.0
 */
public interface HealthInfoEditApiService {

    /**
     * 編集対象と計測値を引き渡す。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param request
     *     編集内容
     * @return 編集できた場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean edit(Long seqHealthInfoId, HealthInfoEditApiRequest request) throws BaseException;
}
