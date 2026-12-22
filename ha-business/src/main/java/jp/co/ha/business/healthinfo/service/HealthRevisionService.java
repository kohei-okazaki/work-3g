package jp.co.ha.business.healthinfo.service;

import java.math.BigDecimal;
import java.util.function.UnaryOperator;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.common.exception.BaseException;

/**
 * 管理者による健康情報の再計算と更新。
 *
 * @version 1.0.0
 */
public interface HealthRevisionService {

    /**
     * 所有者と健康情報の組を確認してから更新する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @param height
     *     身長
     * @param weight
     *     体重
     * @param revision
     *     既存の体組成に対する変更
     * @return 対象が存在した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean revise(Long seqHealthInfoId, Long seqUserId, BigDecimal height, BigDecimal weight,
            UnaryOperator<BodyComposition> revision) throws BaseException;
}
