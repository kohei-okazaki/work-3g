package jp.co.ha.common.web.api;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * API通信のログInterceptor
 * 
 * @version 1.0.0
 */
public class LoggingInterceptor implements ClientHttpRequestInterceptor {

    /** HTTP通信のリクエストとレスポンスの概要を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(LoggingInterceptor.class);

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body,
            ClientHttpRequestExecution execution) throws IOException {

        // 認証情報を含み得るヘッダーは要求・応答とも記録しない。
        logger.debug("Request URI: %s, Request Method: %s, Request Body: %s"
                .formatted(request.getURI(), request.getMethod(), new String(body, StandardCharsets.UTF_8)));
        ClientHttpResponse response = execution.execute(request, body);
        logger.debug("Response Status Code: " + response.getStatusCode());
        return response;

    }

}
