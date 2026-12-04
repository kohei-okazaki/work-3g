package jp.co.ha.root.contents.news.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.component.NewsComponent;
import jp.co.ha.business.dto.NewsDto;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.root.contents.news.request.NewsDeleteApiRequest;
import jp.co.ha.root.contents.news.request.NewsEditApiRequest;
import jp.co.ha.root.contents.news.request.NewsEntryApiRequest;
import jp.co.ha.root.contents.news.service.NewsService;
import jp.co.ha.root.contents.news.service.NewsServiceImpl;
import jp.co.ha.root.type.RootApiResult;

/**
 * お知らせの登録、更新、削除で永続化と通知へ渡す情報を検証する。
 *
 * @version 1.0.0
 */
public class NewsMutationApiTest {

    /**
     * 登録リクエストの本文とタグを永続化用のデータへ変換する。
     *
     * @throws BaseException
     *     お知らせの登録に失敗した場合
     */
    @Test
    void createsNewsWithMatchingTag() throws BaseException {
        NewsComponent component = mock(NewsComponent.class);
        NewsEntryApiController controller = new NewsEntryApiController();
        ReflectionTestUtils.setField(controller, "service",
                service(component, mock(SlackApiComponent.class)));
        NewsEntryApiRequest request = new NewsEntryApiRequest();
        request.setTitle("定期メンテナンス");
        request.setDate("2026/05/10");
        request.setDetail("20時開始");
        NewsEntryApiRequest.Tag tag = new NewsEntryApiRequest.Tag();
        tag.setName("運用");
        tag.setColor("blue");
        request.setTag(tag);

        var response = controller.entry(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var persisted = ArgumentCaptor.forClass(NewsDto.class);
        verify(component).createNews(persisted.capture());
        assertEquals("定期メンテナンス", persisted.getValue().getTitle());
        assertEquals("2026/05/10", persisted.getValue().getDate());
        assertEquals("20時開始", persisted.getValue().getDetail());
        assertEquals("運用", persisted.getValue().getTag().getName());
        assertEquals("blue", persisted.getValue().getTag().getColor());
    }

    /**
     * 更新対象と同じ格納キーに更新後の本文を渡すことを確認する。
     *
     * @throws BaseException
     *     お知らせ本文の編集に失敗した場合
     */
    @Test
    void updatesExistingNewsAtTheSameKey() throws BaseException {
        NewsComponent component = mock(NewsComponent.class);
        NewsInfo entity = new NewsInfo();
        entity.setS3Key("news/record");
        when(component.findById(42L)).thenReturn(Optional.of(entity));
        when(component.getNewsDto("news/record")).thenReturn(new NewsDto());
        NewsEditApiController controller = new NewsEditApiController();
        ReflectionTestUtils.setField(controller, "service",
                service(component, mock(SlackApiComponent.class)));
        NewsEditApiRequest request = new NewsEditApiRequest();
        request.setTitle("変更後の題名");
        request.setDetail("変更後の本文");

        var response = controller.edit(42L, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var persisted = ArgumentCaptor.forClass(NewsDto.class);
        verify(component).updateNews(persisted.capture(), eq("news/record"));
        assertEquals("変更後の題名", persisted.getValue().getTitle());
        assertEquals("変更後の本文", persisted.getValue().getDetail());
    }

    /**
     * お知らせの削除では論理削除、本文削除、Slack通知を順に呼び出す。
     *
     * @throws BaseException
     *     お知らせ本文の削除に失敗した場合
     */
    @Test
    void deletesNewsBeforeReportingDeletion() throws BaseException {
        NewsComponent component = mock(NewsComponent.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        NewsInfo entity = new NewsInfo();
        entity.setS3Key("news/record");
        when(component.findById(42L)).thenReturn(Optional.of(entity));
        NewsDeleteApiController controller = new NewsDeleteApiController();
        ReflectionTestUtils.setField(controller, "service", service(component, slack));

        var response = controller.delete(42L, new NewsDeleteApiRequest());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var actions = inOrder(component, slack);
        actions.verify(component).findById(42L);
        actions.verify(component).updateLongicalDelete(entity);
        actions.verify(component).remove("news/record");
        actions.verify(slack).send(ContentType.ROOT, "お知らせ情報ID=42を削除.");
    }

    /**
     * 削除対象が存在しないときは、保存先と通知先への書き込みが発生しない。
     *
     * @throws BaseException
     *     お知らせの削除処理が失敗した場合
     */
    @Test
    void returnsFailureWhenNewsDoesNotExist() throws BaseException {
        NewsComponent component = mock(NewsComponent.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        when(component.findById(42L)).thenReturn(Optional.empty());
        NewsDeleteApiController controller = new NewsDeleteApiController();
        ReflectionTestUtils.setField(controller, "service", service(component, slack));

        var response = controller.delete(42L, new NewsDeleteApiRequest());

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(RootApiResult.FAILURE, response.getBody().getRootApiResult());
        assertEquals("news_info is not found",
                response.getBody().getErrorList().getFirst().getMessage());
        verify(component).findById(42L);
        verifyNoMoreInteractions(component);
        verifyNoInteractions(slack);
    }

    /**
     * お知らせの永続化と通知をモックへ接続して、実サービスの変換処理を使う。
     *
     * @param component
     *     お知らせの永続化モック
     * @param slack
     *     Slack通知モック
     * @return コントローラーに設定するお知らせサービス
     */
    private NewsService service(NewsComponent component, SlackApiComponent slack) {
        NewsService service = new NewsServiceImpl();
        ReflectionTestUtils.setField(service, "component", component);
        ReflectionTestUtils.setField(service, "slack", slack);
        return service;
    }
}
