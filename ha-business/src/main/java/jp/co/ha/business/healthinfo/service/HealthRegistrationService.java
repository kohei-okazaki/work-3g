package jp.co.ha.business.healthinfo.service;

import java.math.BigDecimal;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 利用者の健康情報の登録。
 *
 * @version 1.0.0
 */
public interface HealthRegistrationService {

    /**
     * 未採番時のトランザクションIDを発行する。
     *
     * @return トランザクションID
     */
    String transactionId();

    /**
     * 入力値と計算結果を登録する。
     *
     * @param seqUserId
     *     ユーザID
     * @param height
     *     身長
     * @param weight
     *     体重
     * @param transactionId
     *     トランザクションID
     * @param composition
     *     体組成
     * @return 採番済みの登録結果
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    HealthInfo register(Long seqUserId, BigDecimal height, BigDecimal weight,
            String transactionId, BodyComposition composition) throws BaseException;
}
