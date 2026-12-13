package jp.co.ha.batch.healthcheck;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.web.api.ApiConnectInfo;
import tools.jackson.databind.JsonNode;

/**
 * Actuator の liveness を問い合わせ、監視対象の API サーバーの稼働状態を判定する。
 *
 * @version 1.0.0
 */
@Component
public class ActuatorHealthCheckClient {

    /** アプリケーションポートに公開する Actuator の死活確認パス */
    private static final String LIVENESS_PATH = "/actuator/health/liveness";
    /** 監視対象へ HTTP リクエストを送信するクライアント */
    private final RestClient restClient;

    /**
     * 監視先から直接返された HTTP ステータスを判定するため、リダイレクトを追跡しないクライアントを構成する。
     *
     * @param restClient
     *     JSON メッセージ変換が設定されたクライアントビルダー
     */
    public ActuatorHealthCheckClient(RestClient.Builder restClient) {
        this.restClient = restClient.requestFactory(new JdkClientHttpRequestFactory())
                .build();
    }

    /**
     * API の接続先ホストとポートを使って死活確認の URL を組み立てる。
     *
     * @param apiBaseUrl
     *     環境ごとに設定された API のベース URL
     * @return Actuator liveness の URL
     */
    public static String livenessUrl(String apiBaseUrl) {
        return URI.create(apiBaseUrl).resolve(LIVENESS_PATH).toString();
    }

    /**
     * HTTP 200 と JSON の UP を確認し、通信ログ用の日時と HTTP ステータスを記録する。
     *
     * @param connection
     *     監視先 URL と通信結果を保持する接続情報
     * @return HTTP 200 かつ JSON の status が UP の場合は true
     */
    @SuppressWarnings("unused")
    public boolean isUp(ApiConnectInfo connection) {
        connection.setRequestDate(DateTimeUtil.getSysDate());
        try {
            return restClient.get().uri(URI.create(connection.getUrlSupplier().get()))
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange((request, response) -> {
                        int statusCode = response.getStatusCode().value();
                        connection.setHttpStatus(HttpStatus.resolve(statusCode));
                        connection.setResponseDate(DateTimeUtil.getSysDate());
                        if (statusCode != HttpStatus.OK.value()) {
                            return false;
                        }
                        JsonNode health = response.bodyTo(JsonNode.class);
                        JsonNode status = health == null ? null : health.get("status");
                        return status != null && status.isString()
                                && "UP".equals(status.stringValue());
                    });
        } catch (RestClientException e) {
            return false;
        }
    }
}
