package jp.co.ha.common.web.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpResponse;

import jp.co.ha.common.web.api.aspect.ApiConnectAspect;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.common.web.form.BaseApiResponse;
import jp.co.ha.common.web.form.JsonEntity;
import tools.jackson.databind.json.JsonMapper;

/**
 * APIのログ処理が通信と戻り値を維持し、JSON表示を生成できることを検証する。
 *
 * @version 1.0.0
 */
public class ApiLoggingTest {

    /**
     * インターセプターがリクエストと本文を変更せずに送信し、同じ応答を返すことを確認する。
     *
     * @throws IOException
     *     テスト用の通信処理で入出力例外が発生した場合
     */
    @Test
    void forwardsTheOriginalRequestAndResponse() throws IOException {
        HttpRequest request = mock(HttpRequest.class);
        when(request.getURI()).thenReturn(URI.create("https://example.test/api"));
        when(request.getMethod()).thenReturn(HttpMethod.POST);
        byte[] body = "{}".getBytes(StandardCharsets.UTF_8);

        ClientHttpRequestExecution execution = mock(ClientHttpRequestExecution.class);
        ClientHttpResponse response = mock(ClientHttpResponse.class);
        when(response.getStatusCode()).thenReturn(HttpStatus.CREATED);
        when(execution.execute(request, body)).thenReturn(response);

        assertSame(response,
                new LoggingInterceptor().intercept(request, body, execution));
        verify(execution).execute(request, body);
        verify(request, never()).getHeaders();
        verify(response, never()).getHeaders();
    }

    /**
     * アスペクトが接続処理の応答と失敗をそのまま呼び出し元へ戻すことを確認する。
     *
     * @throws Throwable
     *     テスト用接続処理で予期しない例外が発生した場合
     */
    @Test
    void aspectPreservesReturnValuesAndExceptions() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        when(joinPoint.getArgs())
                .thenReturn(new Object[] { new ApiMessage(), new ApiConnectInfo() });
        BaseApiResponse response = new ApiMessage();
        when(joinPoint.proceed()).thenReturn(response);
        assertSame(response, new ApiConnectAspect().outApiLog(joinPoint));
        verify(joinPoint).proceed();

        var failure = new IllegalStateException("request failed");
        when(joinPoint.proceed()).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> new ApiConnectAspect().outApiLog(joinPoint)));
    }

    /**
     * 機密情報を扱うクライアントではアスペクトが本文にアクセスしない。
     *
     * @throws Throwable
     *     接続処理で例外が発生した場合
     */
    @Test
    void skipsSensitiveMessages() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        var client = mock(BaseApi.class);
        when(joinPoint.getTarget()).thenReturn(client);
        when(client.isPayloadLoggingEnabled()).thenReturn(false);
        var response = new ApiMessage();
        when(joinPoint.proceed()).thenReturn(response);
        assertSame(response, new ApiConnectAspect().outApiLog(joinPoint));
        verify(joinPoint, never()).getArgs();
    }

    /** JavaBean形式の応答をJSONとして読み取れることを確認する。 */
    @Test
    void rendersAnEntityAsJson() {
        String json = new ApiMessage().toString();
        assertEquals("ok",
                JsonMapper.builder().build().readTree(json).get("message").asString());
    }

    /**
     * APIの入力と出力に共通するログおよびJSON表現を持つ例。
     *
     * @version 1.0.0
     */
    public static class ApiMessage extends JsonEntity
            implements BaseApiRequest, BaseApiResponse {

        /**
         * ログに出力するかを検証するメッセージ本文を取得する。
         *
         * @return JSONのメッセージ本文
         */
        public String getMessage() {
            return "ok";
        }
    }
}
