package jp.co.ha.business.component;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import java.net.URI;
import java.util.UUID;

import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse;
import jp.co.ha.business.api.track.response.BaseTrackApiResponse;
import jp.co.ha.business.db.crud.ApiLogCreateService;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.AwsSqsComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.json.reader.JsonReader;
import jp.co.ha.common.web.api.ApiConnectInfo;
import jp.co.ha.common.web.api.BaseApi;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.db.entity.ApiLog;

/**
 * APIリクエスト・レスポンスから通信ログを組み立て、キュー登録と永続化を行う。
 *
 * @version 1.0.0
 */
@Component
public class ApiLogComponent {

    /** API通信ログをデータベースに登録するサービス */
    private final ApiLogCreateService apiLogCreateService;
    /** API通信ログをSQSの取り込みキューに登録するコンポーネント */
    private final AwsSqsComponent sqs;
    /** API通信ログの送信先キュー名を参照するための設定 */
    private final AwsProperties awsProps;
    /** 書き込みリクエストの本文をJSONへ変換するリーダー */
    private final JsonReader jsonReader;

    /**
     * API通信ログの本文をJSONに変換するリーダーを設定する。
     *
     * @param jsonReader
     *     リクエスト本文をJSONに変換するリーダー
     * @param apiLogCreateService
     *     API通信ログをデータベースに登録するサービス
     * @param sqs
     *     API通信ログをSQSの取り込みキューに登録するコンポーネント
     * @param awsProps
     *     API通信ログの送信先キュー名を参照するための設定
     */
    ApiLogComponent(JsonReader jsonReader, ApiLogCreateService apiLogCreateService,
            AwsSqsComponent sqs, AwsProperties awsProps) {
        this.apiLogCreateService = apiLogCreateService;
        this.sqs = sqs;
        this.awsProps = awsProps;
        this.jsonReader = jsonReader;
    }

    /**
     * トランザクションIDを取得
     *
     * @return トランザクションID
     */
    public String transactionId() {
        return UUID.randomUUID().toString();
    }

    /**
     * API通信ログPayloadを返す<br>
     * 健康管理API用
     *
     * @param api
     *     APIクラス
     * @param connectInfo
     *     API接続情報
     * @param request
     *     APIリクエスト
     * @param response
     *     APIレスポンス
     * @param transactionId
     *     トランザクションID
     * @return API通信ログPayload
     * @throws BaseException
     *     JSONの生成に失敗した場合
     */
    public ApiLogQueuePayload getPayload4AppApi(BaseApi<?, ?> api,
            ApiConnectInfo connectInfo, BaseApiRequest request,
            BaseAppApiResponse response, String transactionId) throws BaseException {

        String apiName = api.getApiName();

        HttpMethod method = api.getHttpMethod();

        URI uri = api.getUri(connectInfo, request);

        String detail = null;
        if (response.getErrorInfo() != null) {
            detail = response.getErrorInfo().getDetail();
        }

        return this.getPayload(connectInfo, request, transactionId, apiName,
                method, uri, detail);
    }

    /**
     * Node APIのログ出力設定に従って通信ログPayloadを作成する。
     *
     * @param api
     *     APIクラス
     * @param connectInfo
     *     API接続情報
     * @param request
     *     APIリクエスト
     * @param response
     *     APIレスポンス
     * @param transactionId
     *     トランザクションID
     * @return API通信ログPayload
     * @throws BaseException
     *     JSONの生成に失敗した場合
     */
    public ApiLogQueuePayload getPayload4NodeApi(BaseApi<?, ?> api,
            ApiConnectInfo connectInfo, BaseApiRequest request,
            BaseNodeApiResponse response, String transactionId) throws BaseException {

        String apiName = api.getApiName();

        HttpMethod method = api.getHttpMethod();

        URI uri = api.getLogUri(api.getUri(connectInfo, request));

        String detail = response.getDetail();

        return this.getPayload(connectInfo, request, transactionId, apiName, method, uri,
                detail);
    }

    /**
     * API通信ログPayloadを返す<br>
     * Track API用
     *
     * @param api
     *     APIクラス
     * @param connectInfo
     *     API接続情報
     * @param request
     *     APIリクエスト
     * @param response
     *     APIレスポンス
     * @param transactionId
     *     トランザクションID
     * @return API通信ログPayload
     * @throws BaseException
     *     JSONの生成に失敗した場合
     */
    public ApiLogQueuePayload getPayload4TrackApi(BaseApi<?, ?> api,
            ApiConnectInfo connectInfo, BaseApiRequest request,
            BaseTrackApiResponse response, String transactionId) throws BaseException {

        String apiName = api.getApiName();

        HttpMethod method = api.getHttpMethod();

        URI uri = api.getUri(connectInfo, request);

        // 健康情報とユーザIDをSQS・API_LOGへ転送しない。
        return this.getPayload(connectInfo, null, transactionId, apiName, method, uri, null);
    }

    /**
     * Actuator の死活確認の通信ログを作成する。
     *
     * @param connectInfo
     *     監視先 URL と通信結果を保持する接続情報
     * @param transactionId
     *     ヘルスチェックジョブで共有するトランザクションID
     * @param apiName
     *     監視対象 API に対応する通信ログ上の名称
     * @param up
     *     死活確認が成功したかどうか
     * @return API通信ログPayload
     * @throws BaseException
     *     通信ログの生成に失敗した場合
     */
    public ApiLogQueuePayload getPayload4HealthCheck(ApiConnectInfo connectInfo,
            String transactionId, String apiName, boolean up) throws BaseException {
        return getPayload(connectInfo, null, transactionId, apiName, HttpMethod.GET,
                URI.create(connectInfo.getUrlSupplier().get()), up ? null : "死活確認に失敗しました。");
    }

    /**
     * キュー情報を登録
     *
     * @param payload
     *     Queue情報
     * @throws BaseException
     *     Queueの登録に失敗した場合
     */
    public void registQueue(ApiLogQueuePayload payload)
            throws BaseException {
        sqs.enqueue(awsProps.apiLogQueueName(), payload, payload.transactionId());
    }

    /**
     * API通信ログを作成する
     *
     * @param payload
     *     API通信ログのSQS-Payload
     */
    public void create(ApiLogQueuePayload payload) {

        ApiLog entity = new ApiLog();

        entity.setTransactionId(payload.transactionId());
        entity.setApiName(payload.apiName());
        entity.setHttpMethod(payload.httpMethod());
        entity.setUrl(payload.url());
        if (HttpMethod.POST == HttpMethod.valueOf(payload.httpMethod())
                || HttpMethod.PUT == HttpMethod.valueOf(payload.httpMethod())) {
            entity.setBody(payload.body());
        }
        entity.setRequestDate(payload.requestDate());

        entity.setHttpStatus(payload.httpStatus());
        entity.setDetail(payload.detail());
        entity.setResponseDate(payload.responseDate());
        entity.setDeleteFlag(false);

        // DB登録
        apiLogCreateService.create(entity);
    }

    /**
     * API通信ログPayloadを作成し、POSTとPUTの場合はリクエスト本文をJSONで格納する。
     *
     * @param connectInfo
     *     API接続情報
     * @param request
     *     リクエスト情報
     * @param transactionId
     *     トランザクションID
     * @param apiName
     *     API名
     * @param method
     *     HTTPメソッド
     * @param url
     *     リクエストURL
     * @param detail
     *     詳細情報
     * @return API通信ログPayload
     * @throws BaseException
     *     JSONの生成に失敗した場合
     */
    private ApiLogQueuePayload getPayload(ApiConnectInfo connectInfo,
            BaseApiRequest request, String transactionId, String apiName,
            HttpMethod method, URI url, String detail) throws BaseException {

        String body = null;
        if (request != null && (HttpMethod.POST == method || HttpMethod.PUT == method)) {
            // 登録リクエストの測定値をSQSやAPI_LOGへ転記しない。
            body = request instanceof HealthInfoRegistApiRequest
                    ? jsonReader.read(java.util.Collections.singletonMap("transaction_id", transactionId))
                    : jsonReader.read(request);
        }

        Integer httpStatus = null;
        if (connectInfo.getHttpStatus() != null) {
            httpStatus = connectInfo.getHttpStatus().value();
        }

        return new ApiLogQueuePayload(transactionId,
                apiName,
                method.toString(),
                url.toString(),
                body,
                connectInfo.getRequestDate(),
                httpStatus,
                detail,
                connectInfo.getResponseDate());
    }

}
