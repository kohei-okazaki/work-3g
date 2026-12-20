package jp.co.ha.business.healthinfo.service;

import java.util.List;
import java.util.function.Supplier;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.common.exception.BaseException;

/**
 * 健康情報の登録依頼と通信ログの記録。
 *
 * @version 1.0.0
 */
public interface HealthSubmissionService {

    /**
     * 単票を登録し、失敗した場合は API エラーを通知する。
     *
     * @param dto
     *     計測値
     * @param seqUserId
     *     ユーザID
     * @return 登録結果
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    HealthInfoRegistApiResponse submit(HealthInfoDto dto, Long seqUserId) throws BaseException;

    /**
     * 同じ利用者の明細を順に送信し、成功行数を集計する。
     *
     * @param requests
     *     利用者の取得後、最初の送信前に全明細を変換する処理
     * @param seqUserId
     *     ユーザID
     * @return 登録成功件数
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    int submitAll(Supplier<List<HealthInfoRegistApiRequest>> requests, Long seqUserId)
            throws BaseException;
}
