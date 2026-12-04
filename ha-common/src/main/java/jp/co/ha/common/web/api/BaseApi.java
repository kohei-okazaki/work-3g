package jp.co.ha.common.web.api;

import java.lang.reflect.Field;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.StringJoiner;

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestBodySpec;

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
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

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
    private static final Logger LOG = LoggerFactory.getLogger(BaseApi.class);
    /** JSON変換と通信ログ出力を共通化した外部APIクライアント。 */
    private static final RestClient REST_CLIENT = createRestClient();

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
            LOG.info("====> API名=" + getApiName() + ",HttpMethod=" + getHttpMethod()
                    + ",URL=" + uri.toString());
            LOG.infoBean(request);

            HttpMethod method = getHttpMethod();
            RequestBodySpec requestSpec = REST_CLIENT.method(method)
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
            LOG.error(errorMessage, e);

        } finally {

            LOG.infoBean(response);
            LOG.info("<==== API名=" + getApiName() + ", HttpStatusCode=" + code);
            if (code != null) {
                connectInfo.setHttpStatus(HttpStatus.valueOf(code.value()));
                connectInfo.setResponseDate(DateTimeUtil.getSysDate());
            }

        }

        return response;
    }

    /**
     * リクエストURIを返す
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
            String baseUrl = apiConnectInfo.getUrlSupplier().get();
            if (HttpMethod.GET == getHttpMethod()) {
                baseUrl += toQueryParameter(request);
            }
            return new URI(baseUrl);
        } catch (URISyntaxException e) {
            throw new SystemRuntimeException(e);
        }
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
     * RestClientを作成する
     *
     * @return JSON変換とHTTPログ出力を設定したRESTクライアント
     */
    private static RestClient createRestClient() {
        JsonMapper jsonMapper = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build();

        JacksonJsonHttpMessageConverter converter = new JacksonJsonHttpMessageConverter(
                jsonMapper);
        return RestClient.builder()
                // 従来と同じ JDK の HTTP 通信実装を使う。
                .requestFactory(new SimpleClientHttpRequestFactory())
                .requestInterceptor(new LoggingInterceptor())
                .configureMessageConverters(
                        converters -> converters.addCustomConverter(converter))
                .build();
    }

    /**
     * クエリパラメータを返す
     *
     * @param request
     *     リクエスト情報
     * @return クエリパラメータ
     * @throws SystemRuntimeException
     *     リクエストからクエリ項目の値を読み取れなかった場合
     */
    private static String toQueryParameter(BaseApiRequest request) {

        StringJoiner sj = new StringJoiner("&");
        try {
            for (Field f : request.getClass().getDeclaredFields()) {

                Object value = BeanUtil
                        .getAccessor(f.getName(), request.getClass(), AccessorType.GETTER)
                        .invoke(request);

                if (value == null) {
                    continue;
                }

                String key = f.getAnnotation(JsonProperty.class).value();
                if (value instanceof BaseEnum) {
                    BaseEnum baseEnum = (BaseEnum) value;
                    sj.add(key + "=" + baseEnum.getValue());
                } else {
                    sj.add(key + "=" + value.toString());
                }
            }

            if (sj.length() == 0) {
                return sj.toString();
            }
            return "?" + sj.toString();

        } catch (Exception e) {
            throw new SystemRuntimeException(e);
        }
    }

}
