package jp.co.ha.business.news.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageRequest;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.NewsInfoSearchService;
import jp.co.ha.business.db.crud.NewsInfoWriteService;
import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.file.json.reader.JsonReader;
import jp.co.ha.db.entity.NewsInfo;

import tools.jackson.databind.json.JsonMapper;

/**
 * お知らせのDB登録、本文の保管、管理者向け通知の整合性を検証する。
 *
 * @version 1.0.0
 */
@ExtendWith(MockitoExtension.class)
public class NewsPublicationServiceImplTest {

    /** お知らせの採番元 */
    @Mock
    private NewsInfoWriteService newsInfoWriteService;
    /** 有効なお知らせの検索先 */
    @Mock
    private NewsInfoSearchService newsInfoSearchService;
    /** 本文の保管先 */
    @Mock
    private AwsS3Component s3;
    /** 管理者向け通知先 */
    @Mock
    private SlackApiComponent slack;
    /** 保管する本文のJSON変換 */
    private static final JsonMapper jsonMapper = JsonMapper.builder().build();
    /** お知らせ管理の検証対象 */
    private NewsPublicationService newsPublicationService;

    /**
     * テストごとに独立した永続化先と通知先を使用する。
     */
    @BeforeEach
    void setUp() {
        newsPublicationService = new NewsPublicationServiceImpl(new JsonReader(jsonMapper),
                newsInfoWriteService, newsInfoSearchService, s3, slack);
    }

    /**
     * 採番されたお知らせ情報IDと本文を同じキーで保存・通知し、UTF-8のバイト数を指定する。
     *
     * @throws BaseException
     *     お知らせの登録に失敗した場合
     * @throws IOException
     *     保存した本文を読み取れない場合
     */
    @Test
    void publishesGeneratedIdAndStoredContent() throws BaseException, IOException {
        var dto = new NewsDto();
        dto.setTitle("更新のお知らせ");
        dto.setDetail("本文");
        doAnswer(invocation -> {
            NewsInfo record = invocation.getArgument(0);
            record.setSeqNewsInfoId(51L);
            return null;
        }).when(newsInfoWriteService).create(any());

        newsPublicationService.createNews(dto);

        var record = ArgumentCaptor.forClass(NewsInfo.class);
        var stream = ArgumentCaptor.forClass(InputStream.class);
        var length = ArgumentCaptor.forClass(Long.class);
        var calls = inOrder(newsInfoWriteService, s3, slack);
        calls.verify(newsInfoWriteService).create(record.capture());
        String key = record.getValue().getS3Key();
        assertTrue(key.startsWith("news/"));
        assertTrue(key.endsWith(".json"));
        assertFalse(record.getValue().getDeleteFlag());
        assertEquals(51L, dto.getSeqNewsInfoId());
        calls.verify(s3).putFile(eq(key), length.capture(), stream.capture());
        byte[] content = stream.getValue().readAllBytes();
        assertEquals(content.length, length.getValue());
        var saved = jsonMapper.readTree(content);
        assertEquals(51L, saved.path("seq_news_info_id").asLong());
        assertEquals("更新のお知らせ", saved.path("title").asString());
        assertEquals("本文", saved.path("detail").asString());
        calls.verify(slack).sendFile(ContentType.ROOT, content, key, "お知らせ登録/編集");
    }

    /**
     * 編集では既存のキーを再利用し、新しい管理レコードを作成しない。
     *
     * @throws BaseException
     *     本文の更新に失敗した場合
     */
    @Test
    void replacesContentAtExistingKey() throws BaseException {
        var dto = new NewsDto();
        dto.setSeqNewsInfoId(51L);
        dto.setTitle("変更後");
        String key = "news/existing.json";
        newsPublicationService.updateNews(dto, key);
        byte[] expected = jsonMapper.writeValueAsBytes(dto);
        verify(s3).putFile(eq(key), eq((long) expected.length), any(InputStream.class));
        verify(slack).sendFile(ContentType.ROOT, expected, key, "お知らせ登録/編集");
        verifyNoInteractions(newsInfoWriteService);
    }

    /**
     * お知らせが見つからない場合は本文を取得しない。
     *
     * @throws BaseException
     *     一覧取得に失敗した場合
     */
    @Test
    void skipsStorageWhenNothingIsPublished() throws BaseException {
        assertTrue(newsPublicationService.getNewsList(PageRequest.of(0, 5)).isEmpty());
        assertTrue(newsPublicationService.findById(19L).isEmpty());
        assertEquals(0L, newsPublicationService.count());
        verify(newsInfoSearchService).findById(19L);
        verify(newsInfoSearchService).countBySeqNewsInfoId(null);
        verifyNoInteractions(s3, slack);
    }

    /**
     * 削除対象のS3キーとお知らせ情報IDを保持し、論理削除と本文削除を対象に限定する。
     *
     * @throws BaseException
     *     本文の削除に失敗した場合
     */
    @Test
    void removesOnlyTheSelectedNews() throws BaseException {
        var record = new NewsInfo();
        record.setSeqNewsInfoId(19L);
        record.setS3Key("news/selected.json");
        record.setDeleteFlag(false);
        when(newsInfoSearchService.findById(19L)).thenReturn(Optional.of(record));
        var selected = newsPublicationService.findById(19L).orElseThrow();
        newsPublicationService.updateLogicalDelete(selected);
        newsPublicationService.remove(selected.getS3Key());
        assertTrue(record.getDeleteFlag());
        assertEquals(19L, record.getSeqNewsInfoId());
        verify(newsInfoWriteService).update(record);
        verify(s3).removeS3ObjectByKeys("news/selected.json");
        verifyNoInteractions(slack);
    }

    /**
     * 登録失敗時に未採番のお知らせを保存・通知しない。
     */
    @Test
    void stopsOnDatabaseFailure() {
        var failure = new DataAccessResourceFailureException("insert failed");
        doThrow(failure).when(newsInfoWriteService).create(any());
        var dto = new NewsDto();
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class,
                () -> newsPublicationService.createNews(dto)));
        assertNull(dto.getSeqNewsInfoId());
        verifyNoInteractions(s3, slack);
    }

    /**
     * 保存に失敗した本文の更新を通知しない。
     *
     * @throws BaseException
     *     保存先のモックを準備できない場合
     */
    @Test
    void stopsBeforeNotificationOnStorageFailure() throws BaseException {
        var failure = new SystemException(new IOException("write failed"));
        doThrow(failure).when(s3).putFile(eq("news/test.json"), anyLong(), any(InputStream.class));
        assertSame(failure, assertThrows(SystemException.class,
                () -> newsPublicationService.updateNews(new NewsDto(), "news/test.json")));
        verifyNoInteractions(slack);
    }
}
