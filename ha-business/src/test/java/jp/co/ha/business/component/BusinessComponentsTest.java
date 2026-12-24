package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.node.BasicHealthInfoCalcApi;
import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.track.HealthInfoMigrateApi;
import jp.co.ha.business.api.track.request.HealthInfoMigrateApiRequest;
import jp.co.ha.business.db.crud.ApiLogCreateService;
import jp.co.ha.business.db.crud.InquiryManagementWriteService;
import jp.co.ha.business.db.crud.NewsInfoSearchService;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.inquiry.dto.InquiryDto;
import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.business.inquiry.service.impl.InquiryManagementServiceImpl;
import jp.co.ha.business.news.service.impl.NewsPublicationServiceImpl;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsSqsComponent;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.json.reader.JsonReader;
import jp.co.ha.common.web.api.ApiConnectInfo;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.NewsInfo;

import tools.jackson.databind.json.JsonMapper;

/**
 * APIログ、お知らせ、問い合わせの処理で外部サービスとDBに渡す内容を検証する。
 *
 * @version 1.0.0
 */
public class BusinessComponentsTest {

    /**
     * 死活確認では本文を記録せず、応答が得られない場合だけ異常の詳細を残す。
     *
     * @param up
     *     死活確認の成功有無
     * @param detail
     *     期待する失敗理由
     * @throws BaseException
     *     通信ログを作成できない場合
     */
    @ParameterizedTest
    @CsvSource({ "true,", "false,死活確認に失敗しました。" })
    void recordsHealthCheckOutcome(boolean up, String detail) throws BaseException {
        var reader = mock(JsonReader.class);
        var logs = new ApiLogComponent(reader, null, null, null);
        var connection = new ApiConnectInfo()
                .withUrlSupplier(() -> "https://api.example.test/health");
        if (up) {
            connection.setHttpStatus(HttpStatus.OK);
        }
        String transaction = logs.transactionId();
        var event = logs.getPayload4HealthCheck(connection, transaction, "health", up);
        assertEquals(transaction, event.transactionId());
        assertEquals("GET", event.httpMethod());
        assertEquals("https://api.example.test/health", event.url());
        assertEquals(up ? 200 : null, event.httpStatus());
        assertEquals(detail, event.detail());
        assertNull(event.body());
        verifyNoInteractions(reader);
    }

    /**
     * 計算APIの異常応答でも相関ID、ステータス、詳細を保持し、GET本文は作らない。
     *
     * @throws BaseException
     *     通信ログを作成できない場合
     */
    @Test
    void recordsCalculationFailureWithoutBody() throws BaseException {
        var api = new BasicHealthInfoCalcApi(RestClient.builder());
        var request = new BasicHealthInfoCalcApiRequest();
        request.setHeight(new BigDecimal("171.5"));
        request.setWeight(new BigDecimal("63.2"));
        var connection = new ApiConnectInfo()
                .withUrlSupplier(() -> "https://calc.example.test/basic");
        connection.setHttpStatus(HttpStatus.BAD_GATEWAY);
        var response = api.getResponse();
        response.setDetail("upstream error");
        var logs = new ApiLogComponent(null, null, null, null);
        var event = logs.getPayload4NodeApi(api, connection, request, response, "tx-20");
        assertEquals("tx-20", event.transactionId());
        assertEquals(api.getApiName(), event.apiName());
        assertEquals("https://calc.example.test/basic", event.url());
        assertEquals(502, event.httpStatus());
        assertEquals("upstream error", event.detail());
        assertNull(event.body());
    }

    /**
     * 連携APIの通信記録には利用者や健康情報を含む本文を残さない。
     *
     * @throws BaseException
     *     通信ログを作成できない場合
     */
    @Test
    void omitsTrackMigrationBody() throws BaseException {
        var api = new HealthInfoMigrateApi(RestClient.builder(), "");
        var request = new HealthInfoMigrateApiRequest();
        var item = new HealthInfoMigrateApiRequest.HealthInfo();
        item.setSeqHealthInfoId(25L);
        item.setCreatedAt(LocalDateTime.of(2026, 5, 4, 3, 2, 1));
        request.setHealthInfoList(List.of(item));
        request.setMigrateFlg(true);
        var connection = new ApiConnectInfo()
                .withUrlSupplier(() -> "https://track.example.test/");
        var json = JsonMapper.builder().build();
        var logs = new ApiLogComponent(new JsonReader(json), null, null, null);

        var event = logs.getPayload4TrackApi(api, connection, request, api.getResponse(),
                "tx-21");
        assertEquals("POST", event.httpMethod());
        assertNull(event.body());
        assertEquals("tx-21", event.transactionId());
        assertEquals(api.getApiName(), event.apiName());
        assertNull(event.detail());
    }

    /**
     * PUTの異常応答では本文と詳細を記録し、ヘッダー用のAPIキーは本文に含めない。
     *
     * @throws BaseException
     *     通信ログを作成できない場合
     */
    @Test
    void omitsApiKeyFromWriteFailureLog() throws BaseException {
        var json = JsonMapper.builder().build();
        var logs = new ApiLogComponent(new JsonReader(json), null, null, null);
        var api = mock(HealthInfoRegistApi.class);
        var request = new HealthInfoRegistApiRequest();
        request.setApiKey("synthetic-key");
        request.setTransactionId("tx-22");
        var connection = new ApiConnectInfo();
        connection.addHeader(ApiConnectInfo.X_API_KEY, request.getApiKey());
        assertFalse(jp.co.ha.common.log.LogMessageFactory.toString(connection).contains(request.getApiKey()));
        assertFalse(jp.co.ha.common.log.LogMessageFactory.toString(request).contains(request.getApiKey()));
        connection.setHttpStatus(HttpStatus.BAD_REQUEST);
        when(api.getHttpMethod()).thenReturn(HttpMethod.PUT);
        when(api.getUri(connection, request))
                .thenReturn(URI.create("https://api.example.test/"));
        var response = new HealthInfoRegistApiResponse();
        var error = new HealthInfoRegistApiResponse.ErrorInfo();
        error.setDetail("invalid input");
        response.setErrorInfo(error);

        var event = logs.getPayload4AppApi(api, connection, request, response, "tx-22");
        assertEquals("PUT", event.httpMethod());
        assertEquals(400, event.httpStatus());
        assertEquals("invalid input", event.detail());
        assertEquals("tx-22",
                json.readTree(event.body()).path("transaction_id").asString());
        assertFalse(json.writeValueAsString(event).contains(request.getApiKey()));
    }

    /**
     * APIログは書き込みリクエストに限りリクエスト本文を記録することを検証する。
     *
     * @param method
     *     記録するHTTPメソッド
     * @param storesBody
     *     リクエスト本文の記録有無
     */
    @ParameterizedTest
    @CsvSource({ "GET, false", "POST, true", "PUT, true" })
    void storesBodyOnlyForWriteRequests(String method, boolean storesBody) {
        var service = mock(ApiLogCreateService.class);
        var logs = new ApiLogComponent(mock(JsonReader.class), service, null, null);

        logs.create(payload(method));

        var entity = ArgumentCaptor.forClass(ApiLog.class);
        verify(service).create(entity.capture());
        assertEquals("tx-19", entity.getValue().getTransactionId());
        assertEquals(202, entity.getValue().getHttpStatus());
        assertEquals(method, entity.getValue().getHttpMethod());
        assertFalse(entity.getValue().getDeleteFlag());
        if (storesBody) {
            assertEquals("test-body", entity.getValue().getBody());
        } else {
            assertNull(entity.getValue().getBody());
        }
    }

    /**
     * SQS用イベントが日付文字列と数値のHTTPステータスを保持し、同一トランザクションにグループ化されることを検証する。
     *
     * @throws BaseException
     *     キュー登録に失敗した場合
     */
    @Test
    void enqueuesApiLogWithTransactionGroup() throws BaseException {
        var sqs = mock(AwsSqsComponent.class);
        var properties = mock(AwsProperties.class);
        var logs = new ApiLogComponent(mock(JsonReader.class), null, sqs, properties);
        when(properties.apiLogQueueName()).thenReturn("api-log-test.fifo");
        var payload = payload("POST");

        logs.registQueue(payload);

        verify(sqs).enqueue("api-log-test.fifo", payload, "tx-19");
        var json = JsonMapper.builder().build();
        var tree = json.readTree(json.writeValueAsString(payload));
        assertEquals(202, tree.get("http_status").asInt());
        assertEquals("2026/05/04 03:02:01", tree.get("request_date").asString());
        assertEquals(payload, json.treeToValue(tree, ApiLogQueuePayload.class));
    }

    /**
     * 健康情報登録の通信ログには取引IDだけを残し、測定値は保存しない。
     *
     * @throws BaseException
     *     APIログの作成に失敗した場合
     */
    @Test
    void serializesPostRequestBodyForApiLog() throws BaseException {
        var json = JsonMapper.builder().build();
        var logs = new ApiLogComponent(new JsonReader(json), null, null, null);
        var api = new HealthInfoRegistApi(RestClient.builder());
        var connection = new ApiConnectInfo()
                .withUrlSupplier(() -> "https://api.example.test/");
        var request = new HealthInfoRegistApiRequest();
        request.setTransactionId("tx-19");
        request.setHeight(new BigDecimal("170.5"));
        request.setWeight(new BigDecimal("65.2"));
        request.setBodyFatPercentage(new BigDecimal("20.3"));
        request.setMuscleMass(new BigDecimal("30.5"));
        request.setWaistCircumference(new BigDecimal("85"));

        var payload = logs.getPayload4AppApi(api, connection, request, api.getResponse(),
                "tx-19");

        var body = json.readTree(payload.body());
        assertEquals("tx-19", body.get("transaction_id").asString());
        assertEquals(1, body.size());
        assertFalse(body.has("height"));
        assertFalse(body.has("weight"));
        assertFalse(body.has("body_fat_percentage"));
        assertFalse(body.has("muscle_mass"));
        assertFalse(body.has("waist_circumference"));
    }

    /**
     * お知らせ一覧が要求したページと降順をDBに渡し、本文とタグをS3から取得することを検証する。
     *
     * @throws BaseException
     *     お知らせの読み込みに失敗した場合
     */
    @Test
    void readsNewsContentFromS3InDatabaseOrder() throws BaseException {
        var search = mock(NewsInfoSearchService.class);
        var s3 = mock(AwsS3Component.class);
        var news =
                instantiateClass(getResolvableConstructor(NewsPublicationServiceImpl.class),
                        new JsonReader(JsonMapper.builder().build()), null, search, s3, null);
        var newest = new NewsInfo();
        newest.setS3Key("news/latest.json");
        var older = new NewsInfo();
        older.setS3Key("news/older.json");
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(newest, older));
        when(s3.getS3ObjectByKey("news/latest.json")).thenReturn(new ByteArrayInputStream(
                """
                        {"seq_news_info_id":19,"title":"最新のお知らせ","tag":{"name":"更新","color":"blue"},"extra":true}
                        """
                        .getBytes(StandardCharsets.UTF_8)));
        when(s3.getS3ObjectByKey("news/older.json"))
                .thenReturn(new ByteArrayInputStream("""
                        {"seq_news_info_id":18,"title":"以前のお知らせ"}
                        """.getBytes(StandardCharsets.UTF_8)));
        var page = PageRequest.of(1, 5);

        var result = news.getNewsList(page);

        assertEquals(List.of(19L, 18L),
                result.stream().map(item -> item.getSeqNewsInfoId()).toList());
        assertEquals("更新", result.getFirst().getTag().getName());
        assertEquals("blue", result.getFirst().getTag().getColor());
        var criteria = ArgumentCaptor.forClass(SelectOption.class);
        verify(search).findAll(criteria.capture());
        assertEquals("SEQ_NEWS_INFO_ID DESC", criteria.getValue().getOrderBy());
        assertEquals(page, criteria.getValue().getPageable());
    }

    /**
     * 問い合わせ登録が先に本文を格納し、同じS3キーをDBとSlack通知に渡すことを検証する。
     *
     * @throws BaseException
     *     問い合わせの格納に失敗した場合
     */
    @Test
    void storesInquiryBeforeNotifyingSlack() throws BaseException {
        var create = mock(InquiryManagementWriteService.class);
        var s3 = mock(AwsS3Component.class);
        var slack = mock(SlackApiComponent.class);
        var inquiries = instantiateClass(getResolvableConstructor(InquiryManagementServiceImpl.class),
                null, create, null, null, s3, null, slack);

        inquiries.regist(new InquiryDto(19L, "title", "01", "message"));

        var key = ArgumentCaptor.forClass(String.class);
        var entity = ArgumentCaptor.forClass(InquiryManagement.class);
        var calls = inOrder(s3, create, slack);
        calls.verify(s3).putFile(key.capture(), eq("message"));
        calls.verify(create).create(entity.capture());
        calls.verify(slack).sendFile(eq(SlackApiComponent.ContentType.DASHBOARD),
                any(byte[].class),
                eq(key.getValue()), eq("問い合わせ登録"), any(String.class));
        assertTrue(key.getValue().startsWith("inquiry/19/"));
        assertEquals(key.getValue(), entity.getValue().getS3Key());
        assertEquals(19L, entity.getValue().getSeqUserId());
        assertEquals("title", entity.getValue().getTitle());
        assertEquals("01", entity.getValue().getInquiryType());
        assertEquals(InquiryManagementService.Status.NOT_STARTED.getValue(),
                entity.getValue().getInquiryStatus());
        assertFalse(entity.getValue().getDeleteFlag());
    }

    /**
     * 通信時刻が固定のテスト用APIログを作る。
     *
     * @param method
     *     テストするHTTPメソッド
     * @return SQSに渡せるAPIログのイベント
     */
    private ApiLogQueuePayload payload(String method) {
        var requestDate = LocalDateTime.of(2026, 5, 4, 3, 2, 1);
        return new ApiLogQueuePayload("tx-19", "test-api", method,
                "https://api.example.test/",
                "test-body", requestDate, 202, "accepted", requestDate.plusSeconds(1));
    }
}
