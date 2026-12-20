package jp.co.ha.root.contents.news.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsMaintenanceService;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.business.news.service.impl.NewsMaintenanceServiceImpl;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.root.contents.news.request.NewsDeleteApiRequest;
import jp.co.ha.root.contents.news.request.NewsEditApiRequest;
import jp.co.ha.root.contents.news.request.NewsEntryApiRequest;
import jp.co.ha.root.contents.news.service.impl.NewsDeleteApiServiceImpl;
import jp.co.ha.root.contents.news.service.impl.NewsEditApiServiceImpl;
import jp.co.ha.root.contents.news.service.impl.NewsEntryApiServiceImpl;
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
        NewsPublicationService component = mock(NewsPublicationService.class);
        NewsEntryApiController controller = new NewsEntryApiController(null, null,
                instantiateClass(getResolvableConstructor(NewsEntryApiServiceImpl.class),
                        component));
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
        NewsPublicationService component = mock(NewsPublicationService.class);
        NewsInfo entity = new NewsInfo();
        entity.setS3Key("news/record");
        when(component.findById(42L)).thenReturn(Optional.of(entity));
        when(component.getNewsDto("news/record")).thenReturn(new NewsDto());
        NewsEditApiController controller = new NewsEditApiController(null, null,
                instantiateClass(getResolvableConstructor(NewsEditApiServiceImpl.class),
                        maintenanceService(component, mock(SlackApiComponent.class))));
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
        NewsPublicationService component = mock(NewsPublicationService.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        NewsInfo entity = new NewsInfo();
        entity.setS3Key("news/record");
        when(component.findById(42L)).thenReturn(Optional.of(entity));
        NewsDeleteApiController controller = new NewsDeleteApiController(null, null,
                instantiateClass(getResolvableConstructor(NewsDeleteApiServiceImpl.class),
                        maintenanceService(component, slack)));

        var response = controller.delete(42L, new NewsDeleteApiRequest());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var actions = inOrder(component, slack);
        actions.verify(component).findById(42L);
        actions.verify(component).updateLogicalDelete(entity);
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
        NewsPublicationService component = mock(NewsPublicationService.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        when(component.findById(42L)).thenReturn(Optional.empty());
        NewsDeleteApiController controller = new NewsDeleteApiController(null, null,
                instantiateClass(getResolvableConstructor(NewsDeleteApiServiceImpl.class),
                        maintenanceService(component, slack)));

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
     * お知らせの更新処理をテスト用の永続化と通知先に接続する。
     *
     * @param newsPublicationService
     *     お知らせの永続化
     * @param slack
     *     通知先
     * @return 更新・削除の業務サービス
     */
    private NewsMaintenanceService maintenanceService(NewsPublicationService newsPublicationService,
            SlackApiComponent slack) {
        return instantiateClass(getResolvableConstructor(NewsMaintenanceServiceImpl.class),
                newsPublicationService, slack);
    }
}
