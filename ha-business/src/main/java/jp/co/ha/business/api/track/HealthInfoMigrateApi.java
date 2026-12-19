package jp.co.ha.business.api.track;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import jp.co.ha.business.api.track.request.HealthInfoMigrateApiRequest;
import jp.co.ha.business.api.track.response.BaseTrackApiResponse.TrackApiResult;
import jp.co.ha.business.api.track.response.HealthInfoMigrateApiResponse;
import jp.co.ha.business.api.type.ApiNameType;
import jp.co.ha.common.web.api.BaseApi;

/**
 * 健康情報連携API
 *
 * @version 1.0.0
 */
@Component
public class HealthInfoMigrateApi
        extends BaseApi<HealthInfoMigrateApiRequest, HealthInfoMigrateApiResponse> {

    /**
     * JSON変換後の本文を署名し、通信ログを概要に限定する。
     *
     * @param restClientBuilder
     *     HTTPメッセージ変換が設定されたビルダー
     * @param signingKey
     *     連携バッチとTrackだけで共有する署名鍵
     */
    public HealthInfoMigrateApi(RestClient.Builder restClientBuilder,
            @Value("${TRACK_SIGNING_KEY:}") String signingKey) {
        super(restClientBuilder.clone().requestInterceptor((request, body, execution) -> {
            String timestamp = Long.toString(Instant.now().getEpochSecond());
            String prefix = request.getMethod().name() + "\n" + request.getURI().getRawPath()
                    + "\n" + timestamp + "\n";
            String signature = sign(signingKey, prefix, body);
            request.getHeaders().set("X-Track-Timestamp", timestamp);
            request.getHeaders().set(HttpHeaders.AUTHORIZATION, "Track-HMAC " + signature);
            return execution.execute(request, body);
        }), false);
    }

    /**
     * 対象利用者と全明細を含む送信バイト列の認証コードを作成する。
     *
     * @param key
     *     環境別の署名鍵
     * @param prefix
     *     メソッド、パス、送信時刻
     * @param body
     *     送信するJSON
     * @return 小文字の16進表現
     * @throws IOException
     *     未設定または署名に失敗した場合
     */
    private static String sign(String key, String prefix, byte[] body) throws IOException {
        if (key.isBlank() || key.getBytes(UTF_8).length < 32) {
            throw new IOException("Track署名鍵の設定が不正です。");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(UTF_8), mac.getAlgorithm()));
            mac.update(prefix.getBytes(UTF_8));
            return HexFormat.of().formatHex(mac.doFinal(body));
        } catch (GeneralSecurityException e) {
            throw new IOException("Track署名に失敗しました。", e);
        }
    }

    @Override
    public HealthInfoMigrateApiResponse getResponse() {
        return new HealthInfoMigrateApiResponse();
    }

    @Override
    public HttpMethod getHttpMethod() {
        return HttpMethod.POST;
    }

    @Override
    public String getApiName() {
        return ApiNameType.TRACK_API_MIGRATE_HEALTH_INFO.getValue();
    }

    @Override
    public void bindErrorInfo(HealthInfoMigrateApiResponse response,
            String errorMessage) {
        response.setResult(TrackApiResult.FAILURE);
    }

}
