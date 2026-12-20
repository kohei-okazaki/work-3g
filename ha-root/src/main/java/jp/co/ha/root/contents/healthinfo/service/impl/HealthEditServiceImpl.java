package jp.co.ha.root.contents.healthinfo.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.healthinfo.service.HealthRevisionService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoEditApiRequest;
import jp.co.ha.root.contents.healthinfo.service.HealthEditService;

/**
 * 管理 API の編集リクエストの変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class HealthEditServiceImpl implements HealthEditService {

    /** 健康情報の編集 */
    private final HealthRevisionService revision;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param revision
     *     健康情報の編集
     */
    public HealthEditServiceImpl(HealthRevisionService revision) {
        this.revision = revision;
    }

    @Override
    public boolean edit(Long id, HealthInfoEditApiRequest request) throws BaseException {
        return revision.revise(id, request.getSeqUserId(), request.getHeight(), request.getWeight());
    }
}
