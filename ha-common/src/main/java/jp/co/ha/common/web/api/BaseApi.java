package jp.co.ha.common.web.api;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.lang.reflect.Field;
import java.net.URI;
import java.net.URISyntaxException;

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestBodySpec;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.type.BaseEnum;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.BeanUtil.AccessorType;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.common.web.form.BaseApiResponse;

/**
 * 基底API通信クラス<br>
 * 外部サーバとのHTTP通信を行うAPIは本クラスを継承すること<br>
 * 呼び出し元からは基本的に以下の手順でAPI通信をする<br>
 *
 * <pre>
 * ApiConnectInfo apiConnectInfo = new ApiConnectInfo();
 * apiConnectInfo.setUrlSupplier(() -> リクエストURL);
 * XXXAPIのインスタンス.callApi(XXXAPIリクエスト, apiConnectInfo);
 * </pre>
 *
 * リクエストヘッダーを任意で設定したい場合、以下の方法で設定する<br>
 *
 * <pre>
 * ApiConnectInfo apiConnectInfo = new ApiConnectInfo();
 * apiConnectInfo.addHeader("Header-Key1", "Header-Value1");
 * apiConnectInfo.addHeader("Header-Key2", "Header-Value2");
 * apiConnectInfo.addHeader("Header-Key3", "Header-Value3");
 * apiConnectInfo.setUrlSupplier(() -> リクエストURL);
 * XXXAPIのインスタンス.callApi(XXXAPIリクエスト, apiConnectInfo);
 * </pre>
 *
 * @param <Rq>
 *     リクエスト
 * @param <Rs>
 *     レスポンス
 * @version 1.0.0
 */
public abstract class BaseApi<Rq extends BaseApiRequest, Rs extends BaseApiResponse> {

    /** 外部APIの呼び出しと通信失敗を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(BaseApi.class);
    /** JSON変換と通信ログ出力を共通化した外部APIクライアント。 */
    private final RestClient restClient;
    /** クエリ、本文や例外詳細を通信ログに含めるか。 */
    private final boolean logPayload;

    /**
     * Spring Bootが設定したJSON変換を利用し、外部API用の通信方式とログ出力を設定する。
     *
     * @param restClient
     *     Spring Bootが自動構成したビルダー
     */
    protected BaseApi(RestClient.Builder restClient) {
        this(restClient, true);
    }

    /**
     * 機密情報を扱うクライアントは通信概要だけを記録する。
     *
     * @param builder
     *     HTTPクライアントのビルダー
     * @param logPayload
     *     クエリ・本文・例外詳細を記録する場合はtrue
     */
    protected BaseApi(RestClient.Builder builder, boolean logPayload) {
        this.logPayload = logPayload;
        builder.requestFactory(new SimpleClientHttpRequestFactory());
        if (logPayload) {
            builder.requestInterceptor(new LoggingInterceptor());
        }
        this.restClient = builder.build();
    }

    /**
     * 共通の通信アスペクトにも本文の記録可否を伝える。
     *
     * @return 本文のログ出力を許可する場合はtrue
     */
    public boolean isPayloadLoggingEnabled() {
        return logPayload;
    }

    /**
     * APIを呼び出す
     *
     * @param request
     *     APIリクエスト
     * @param connectInfo
     *     API接続に必要な情報
     * @return APIレスポンス
     */
    @SuppressWarnings("unchecked")
    public Rs callApi(Rq request, ApiConnectInfo connectInfo) {

        Rs response = getResponse();
        HttpStatusCode code = null;
        try {

            URI uri = getUri(connectInfo, request);
            logger.info("====> API名=" + getApiName() + ",HttpMethod=" + getHttpMethod()
                    + ",URL=" + getLogUri(uri));
            if (logPayload) {
                logger.infoBean(request);
            }

            HttpMethod method = getHttpMethod();
            RequestBodySpec requestSpec = restClient.method(method)
                    .uri(uri)
                    .accept(MediaType.APPLICATION_JSON)
                    .acceptCharset(connectInfo.getCharset());

            switch (method.name()) {
            case "POST", "PUT" -> requestSpec.contentType(MediaType.APPLICATION_JSON);
            case "GET", "DELETE" -> {
            }
            default -> throw new IllegalStateException(
                    "Unsupported HttpMethod: " + method);
            }

            requestSpec
                    .headers(headers -> connectInfo.getHeaderMap().forEach(headers::add));
            if (request != null && !HttpMethod.GET.equals(method)) {
                if (HttpMethod.DELETE.equals(method)) {
                    requestSpec.contentType(MediaType.APPLICATION_JSON);
                }
                requestSpec.body(request);
            }

            connectInfo.setRequestDate(DateTimeUtil.getSysDate());
            ResponseEntity<Rs> responseEntity = requestSpec.retrieve()
                    .toEntity((Class<Rs>) response.getClass());
            code = responseEntity.getStatusCode();
            response = responseEntity.getBody();

        } catch (Exception e) {

            String errorMessage = "通信エラーです.";
            bindErrorInfo(response, errorMessage);
            if (logPayload) {
                logger.error(errorMessage, e);
            } else {
                logger.error(errorMessage + e.getClass().getSimpleName());
            }

        } finally {

            if (logPayload) {
                logger.infoBean(response);
            }
            logger.info("<==== API名=" + getApiName() + ", HttpStatusCode=" + code);
            if (code != null) {
                connectInfo.setHttpStatus(HttpStatus.valueOf(code.value()));
                connectInfo.setResponseDate(DateTimeUtil.getSysDate());
            }

        }

        return response;
    }

    /**
     * リクエストURIを返す。GETの場合は接続先の既存クエリにリクエストの項目を追加する。
     *
     * @param apiConnectInfo
     *     API接続情報
     * @param request
     *     リクエスト情報
     * @return リクエストURI
     * @throws SystemRuntimeException
     *     接続先のURLが不正か、クエリパラメータを生成できなかった場合
     */
    public URI getUri(ApiConnectInfo apiConnectInfo, BaseApiRequest request) {

        try {
            URI baseUri = new URI(apiConnectInfo.getUrlSupplier().get());
            if (!HttpMethod.GET.equals(getHttpMethod())) {
                return baseUri;
            }
            MultiValueMap<String, String> queryParams = getEncodedQueryParams(request);
            if (queryParams.isEmpty()) {
                return baseUri;
            }
            return UriComponentsBuilder.fromUri(baseUri)
                    .queryParams(queryParams)
                    .build(true)
                    .toUri();
        } catch (URISyntaxException | IllegalArgumentException e) {
            throw new SystemRuntimeException(e);
        }
    }

    /**
     * 機密情報を扱うクライアントでは送信先のクエリを通信ログから除く。
     *
     * @param uri
     *     実際の送信先
     * @return ログに記録するURI
     */
    public URI getLogUri(URI uri) {
        if (logPayload || uri.getRawQuery() == null) {
            return uri;
        }
        return UriComponentsBuilder.fromUri(uri).replaceQuery(null).build(true).toUri();
    }

    /**
     * APIレスポンスを返す
     *
     * @return APIレスポンス
     */
    public abstract Rs getResponse();

    /**
     * HTTPメソッドを返す
     *
     * @return HTTPメソッド
     */
    public abstract HttpMethod getHttpMethod();

    /**
     * API名を返す
     *
     * @return API名
     */
    public abstract String getApiName();

    /**
     * レスポンス情報にエラー情報を割り当てる
     *
     * @param response
     *     レスポンス情報
     * @param errorMessage
     *     エラーメッセージ
     */
    public abstract void bindErrorInfo(Rs response, String errorMessage);

    /**
     * リクエストクラス自身が宣言する項目をクエリパラメータに変換する。<br>
     * 項目名は {@link JsonProperty} に従い、{@link BaseEnum} はコード値を用いる。<br>
     * nullの項目は省略し、空文字は値として残す。
     *
     * @param request
     *     リクエスト情報
     * @return 名前と値をUTF-8でエンコードしたクエリパラメータ
     * @throws SystemRuntimeException
     *     リクエストからクエリ項目の値を読み取れなかった場合
     */
    private static MultiValueMap<String, String> getEncodedQueryParams(BaseApiRequest request) {

        MultiValueMap<String, String> queryParams = new LinkedMultiValueMap<>();
        try {
            Class<?> requestClass = request.getClass();
            for (Field field : requestClass.getDeclaredFields()) {
                Object value = BeanUtil
                        .getAccessor(field.getName(), requestClass, AccessorType.GETTER)
                        .invoke(request);

                if (value == null) {
                    continue;
                }

                String name = field.getAnnotation(JsonProperty.class).value();
                String queryValue = value instanceof BaseEnum baseEnum
                        ? String.valueOf(baseEnum.getValue())
                        : value.toString();
                // クエリの受信側で「+」が空白として解釈されないよう、予約文字もエンコードする。
                queryParams.add(UriUtils.encode(name, UTF_8), UriUtils.encode(queryValue, UTF_8));
            }
        } catch (Exception e) {
            throw new SystemRuntimeException(e);
        }
        return queryParams;
    }

}
