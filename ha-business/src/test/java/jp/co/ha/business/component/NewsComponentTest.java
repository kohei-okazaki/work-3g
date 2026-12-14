package jp.co.ha.business.component;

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
import jp.co.ha.business.db.crud.create.NewsInfoCreateService;
import jp.co.ha.business.db.crud.read.NewsInfoSearchService;
import jp.co.ha.business.db.crud.update.NewsInfoUpdateService;
import jp.co.ha.business.dto.NewsDto;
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
public class NewsComponentTest {

    /** お知らせの採番元 */
    @Mock
    private NewsInfoCreateService create;
    /** 論理削除の反映先 */
    @Mock
    private NewsInfoUpdateService update;
    /** 有効なお知らせの検索先 */
    @Mock
    private NewsInfoSearchService search;
    /** 本文の保管先 */
    @Mock
    private AwsS3Component storage;
    /** 管理者向け通知先 */
    @Mock
    private SlackApiComponent slack;
    /** 保管する本文のJSON変換 */
    private static final JsonMapper JSON = JsonMapper.builder().build();
    /** お知らせ管理の検証対象 */
    private NewsComponent news;

    /**
     * テストごとに独立した永続化先と通知先を使用する。
     */
    @BeforeEach
    void setUp() {
        news = new NewsComponent(new JsonReader(JSON), create, update, search, storage, slack);
    }

    /**
     * 採番されたIDと本文を同じキーで保存・通知し、UTF-8のバイト数を指定する。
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
        }).when(create).create(any());

        news.createNews(dto);

        var record = ArgumentCaptor.forClass(NewsInfo.class);
        var stream = ArgumentCaptor.forClass(InputStream.class);
        var length = ArgumentCaptor.forClass(Long.class);
        var calls = inOrder(create, storage, slack);
        calls.verify(create).create(record.capture());
        String key = record.getValue().getS3Key();
        assertTrue(key.startsWith("news/"));
        assertTrue(key.endsWith(".json"));
        assertFalse(record.getValue().getDeleteFlag());
        assertEquals(51L, dto.getSeqNewsInfoId());
        calls.verify(storage).putFile(eq(key), length.capture(), stream.capture());
        byte[] content = stream.getValue().readAllBytes();
        assertEquals(content.length, length.getValue());
        var saved = JSON.readTree(content);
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
        news.updateNews(dto, key);
        byte[] expected = JSON.writeValueAsBytes(dto);
        verify(storage).putFile(eq(key), eq((long) expected.length), any(InputStream.class));
        verify(slack).sendFile(ContentType.ROOT, expected, key, "お知らせ登録/編集");
        verifyNoInteractions(create);
    }

    /**
     * お知らせが見つからない場合は本文を取得しない。
     *
     * @throws BaseException
     *     一覧取得に失敗した場合
     */
    @Test
    void skipsStorageWhenNothingIsPublished() throws BaseException {
        assertTrue(news.getNewsList(PageRequest.of(0, 5)).isEmpty());
        assertTrue(news.findById(19L).isEmpty());
        assertEquals(0L, news.count());
        verify(search).findById(19L);
        verify(search).countBySeqNewsInfoId(null);
        verifyNoInteractions(storage, slack);
    }

    /**
     * 削除対象のキーとIDを保持し、論理削除と本文削除を対象に限定する。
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
        when(search.findById(19L)).thenReturn(Optional.of(record));
        var selected = news.findById(19L).orElseThrow();
        news.updateLongicalDelete(selected);
        news.remove(selected.getS3Key());
        assertTrue(record.getDeleteFlag());
        assertEquals(19L, record.getSeqNewsInfoId());
        verify(update).update(record);
        verify(storage).removeS3ObjectByKeys("news/selected.json");
        verifyNoInteractions(slack);
    }

    /**
     * 登録失敗時に未採番のお知らせを保存・通知しない。
     */
    @Test
    void stopsOnDatabaseFailure() {
        var failure = new DataAccessResourceFailureException("insert failed");
        doThrow(failure).when(create).create(any());
        var dto = new NewsDto();
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class, () -> news.createNews(dto)));
        assertNull(dto.getSeqNewsInfoId());
        verifyNoInteractions(storage, slack);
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
        doThrow(failure).when(storage).putFile(eq("news/test.json"), anyLong(), any(InputStream.class));
        assertSame(failure, assertThrows(SystemException.class,
                () -> news.updateNews(new NewsDto(), "news/test.json")));
        verifyNoInteractions(slack);
    }
}
