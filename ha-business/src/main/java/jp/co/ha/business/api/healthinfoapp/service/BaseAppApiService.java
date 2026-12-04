package jp.co.ha.business.api.healthinfoapp.service;

import jp.co.ha.business.api.healthinfoapp.request.BaseAppApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.common.exception.BaseException;

/**
 * 健康管理APIのリクエスト検証と、業務処理によるレスポンスの組み立てを定義する。
 *
 * @param <Rq>
 *     リクエスト
 * @param <Rs>
 *     レスポンス
 * @version 1.0.0
 */
public interface BaseAppApiService<Rq extends BaseAppApiRequest, Rs extends BaseAppApiResponse> {

    /**
     * リクエストが対象APIの利用条件を満たしているかを検証する。
     *
     * @param request
     *     APIリクエスト
     * @throws BaseException
     *     リクエストが利用条件を満たさない場合
     */
    void checkRequest(Rq request) throws BaseException;

    /**
     * APIで要求された業務処理を実行し、応答に結果を反映する。
     *
     * @param request
     *     APIリクエスト
     * @param response
     *     APIレスポンス
     * @throws BaseException
     *     照会対象が存在しないなど、対応する業務処理を完了できない場合
     */
    void execute(Rq request, Rs response) throws BaseException;
}
