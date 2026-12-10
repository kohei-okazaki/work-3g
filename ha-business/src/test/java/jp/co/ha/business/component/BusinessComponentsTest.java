package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.db.crud.create.ApiLogCreateService;
import jp.co.ha.business.db.crud.create.InquiryManagementCreateService;
import jp.co.ha.business.db.crud.read.NewsInfoSearchService;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.dto.InquiryDto;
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
     * APIログは書き込みリクエストに限りリクエスト本文を記録することを検証する。
     *
     * @param method
     *     記録するHTTPメソッド
     * @param storesBody
     *     リクエスト本文の記録有無
     */
    @ParameterizedTest
    @CsvSource({"GET, false", "POST, true", "PUT, true"})
    void storesBodyOnlyForWriteRequests(String method, boolean storesBody) {
        var service = mock(ApiLogCreateService.class);
        var logs = new ApiLogComponent(mock(JsonReader.class));
        ReflectionTestUtils.setField(logs, "createService", service);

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
        var logs = new ApiLogComponent(mock(JsonReader.class));
        ReflectionTestUtils.setField(logs, "sqs", sqs);
        ReflectionTestUtils.setField(logs, "awsProps", properties);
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
     * POSTのAPI通信ログ本文で、健康情報登録リクエストのJSON項目名と値の型を維持することを検証する。
     *
     * @throws BaseException
     *     APIログの作成に失敗した場合
     */
    @Test
    void serializesPostRequestBodyForApiLog() throws BaseException {
        var json = JsonMapper.builder().build();
        var logs = new ApiLogComponent(new JsonReader(json));
        var api = new HealthInfoRegistApi();
        var connection = new ApiConnectInfo().withUrlSupplier(() -> "https://api.example.test/");
        var request = new HealthInfoRegistApiRequest();
        request.setTransactionId("tx-19");
        request.setHeight(new BigDecimal("170.5"));

        var payload = logs.getPayload4AppApi(api, connection, request, api.getResponse(), "tx-19");

        var body = json.readTree(payload.body());
        assertEquals("tx-19", body.get("transaction_id").asString());
        assertTrue(body.get("height").isNumber());
        assertEquals(170.5, body.get("height").asDouble());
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
        var news = new NewsComponent(new JsonReader(JsonMapper.builder().build()));
        ReflectionTestUtils.setField(news, "searchService", search);
        ReflectionTestUtils.setField(news, "s3", s3);
        var newest = new NewsInfo();
        newest.setS3Key("news/latest.json");
        var older = new NewsInfo();
        older.setS3Key("news/older.json");
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(newest, older));
        when(s3.getS3ObjectByKey("news/latest.json")).thenReturn(new ByteArrayInputStream("""
                {"seq_news_info_id":19,"title":"最新のお知らせ","tag":{"name":"更新","color":"blue"},"extra":true}
                """.getBytes(StandardCharsets.UTF_8)));
        when(s3.getS3ObjectByKey("news/older.json")).thenReturn(new ByteArrayInputStream("""
                {"seq_news_info_id":18,"title":"以前のお知らせ"}
                """.getBytes(StandardCharsets.UTF_8)));
        var page = PageRequest.of(1, 5);

        var result = news.getNewsList(page);

        assertEquals(List.of(19L, 18L), result.stream().map(item -> item.getSeqNewsInfoId()).toList());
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
        var create = mock(InquiryManagementCreateService.class);
        var s3 = mock(AwsS3Component.class);
        var slack = mock(SlackApiComponent.class);
        var inquiries = new InquiryComponent();
        ReflectionTestUtils.setField(inquiries, "createService", create);
        ReflectionTestUtils.setField(inquiries, "s3", s3);
        ReflectionTestUtils.setField(inquiries, "slack", slack);

        inquiries.regist(new InquiryDto(19L, "title", "01", "message"));

        var key = ArgumentCaptor.forClass(String.class);
        var entity = ArgumentCaptor.forClass(InquiryManagement.class);
        var calls = inOrder(s3, create, slack);
        calls.verify(s3).putFile(key.capture(), eq("message"));
        calls.verify(create).create(entity.capture());
        calls.verify(slack).sendFile(eq(SlackApiComponent.ContentType.DASHBOARD), any(byte[].class),
                eq(key.getValue()), eq("問い合わせ登録"), any(String.class));
        assertTrue(key.getValue().startsWith("inquiry/19/"));
        assertEquals(key.getValue(), entity.getValue().getS3Key());
        assertEquals(19L, entity.getValue().getSeqUserId());
        assertEquals("title", entity.getValue().getTitle());
        assertEquals("01", entity.getValue().getInquiryType());
        assertEquals(InquiryComponent.Status.NOT_STARTED.getValue(), entity.getValue().getInquiryStatus());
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
        return new ApiLogQueuePayload("tx-19", "test-api", method, "https://api.example.test/",
                "test-body", requestDate, 202, "accepted", requestDate.plusSeconds(1));
    }
}
