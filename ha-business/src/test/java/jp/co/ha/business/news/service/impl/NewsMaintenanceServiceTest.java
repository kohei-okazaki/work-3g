package jp.co.ha.business.news.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.db.entity.NewsInfo;

/**
 * お知らせの編集と削除の回帰テスト。
 *
 * @version 1.0.0
 */
public class NewsMaintenanceServiceTest {

    /**
     * 既存のタグとお知らせ情報IDを保持して同じキーに保存する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void keepsPublishedMetadata() throws Exception {
        var publication = mock(NewsPublicationService.class);
        var news = new NewsMaintenanceServiceImpl(publication, null);
        var row = new NewsInfo();
        row.setS3Key("news/test");
        var dto = new NewsDto();
        dto.setSeqNewsInfoId(12L);
        var tag = new NewsDto.Tag();
        tag.setName("保守");
        tag.setColor("blue");
        dto.setTag(tag);
        when(publication.findById(12L)).thenReturn(Optional.of(row));
        when(publication.getNewsDto("news/test")).thenReturn(dto);
        assertTrue(news.edit(12L, "更新", "2026/01/01", "内容"));
        verify(publication).updateNews(dto, "news/test");
        assertEquals(12L, dto.getSeqNewsInfoId());
        assertEquals("保守", dto.getTag().getName());
        assertEquals("blue", dto.getTag().getColor());
        assertEquals("更新", dto.getTitle());
        assertEquals("2026/01/01", dto.getDate());
        assertEquals("内容", dto.getDetail());
    }

    /**
     * 管理情報と本文を削除してから通知する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void deletesBeforeNotifying() throws Exception {
        var publication = mock(NewsPublicationService.class);
        var slack = mock(SlackApiComponent.class);
        var news = new NewsMaintenanceServiceImpl(publication, slack);
        var row = new NewsInfo();
        row.setS3Key("news/test");
        when(publication.findById(12L)).thenReturn(Optional.of(row));
        assertTrue(news.delete(12L));
        var actions = inOrder(publication, slack);
        actions.verify(publication).updateLogicalDelete(row);
        actions.verify(publication).remove("news/test");
        actions.verify(slack).send(ContentType.ROOT, "お知らせ情報ID=12を削除.");
    }

    /**
     * 存在しないお知らせでは保存も通知もしない。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void rejectsMissingNews() throws Exception {
        var publication = mock(NewsPublicationService.class);
        var slack = mock(SlackApiComponent.class);
        var news = new NewsMaintenanceServiceImpl(publication, slack);
        assertFalse(news.delete(12L));
        assertFalse(news.edit(12L, "変更", "2026/01/01", "内容"));
        verify(publication, times(2)).findById(12L);
        verifyNoMoreInteractions(publication, slack);
    }

}
