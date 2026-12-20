package jp.co.ha.root.contents.note.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.RootUserNoteInfoSearchService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.note.request.NoteListApiRequest;
import jp.co.ha.root.contents.note.service.impl.NoteServiceTestFactory;

/**
 * メモ一覧とページングの総件数が、同じ管理者ユーザの有効なメモを対象とすることを確認する。
 *
 * @version 1.0.0
 */
public class NoteListApiControllerTest {

    /**
     * 指定ユーザの次ページにあるメモを本文とともに返し、保存先を公開しない。
     *
     * @throws Exception
     *     HTTP要求の実行に失敗した場合
     */
    @Test
    void returnsNotesWithJoinedLinesAndOwnerPaging() throws Exception {
        var search = mock(RootUserNoteInfoSearchService.class);
        var storage = mock(AwsS3Component.class);
        var note = new RootUserNoteInfo();
        note.setSeqRootUserNoteInfoId(17L);
        note.setSeqRootLoginInfoId(42L);
        note.setS3Key("note/42/sample.txt");
        note.setTitle("引継ぎ");
        note.setRegDate(LocalDateTime.of(2024, 2, 29, 23, 59, 59));
        note.setUpdateDate(LocalDateTime.of(2024, 3, 1, 0, 0));
        when(search.findBySeqLoginId(eq(42L), any(SelectOption.class)))
                .thenReturn(List.of(note));
        when(search.countBySeqLoginId(42L)).thenReturn(6L);
        when(storage.getS3ObjectByKey(note.getS3Key()))
                .thenReturn(new ByteArrayInputStream(
                        "first\r\n\nlast\n".getBytes(StandardCharsets.UTF_8)));
        var properties = mock(ApplicationProperties.class);
        when(properties.notePage()).thenReturn(5);
        var mvc = MockMvcBuilders.standaloneSetup(
                new NoteListApiController(properties, null,
                        new NoteServiceTestFactory(null, search, storage, null).list())).build();

        mvc.perform(get("/api/root/note").param("seq_login_id", "42").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(content()
                        .json("""
                                {"result":"0","note_list":[{"seq_root_user_note_info_id":17,"title":"引継ぎ",
                                "detail":"firstlast","reg_date":"2024/02/29 23:59:59","update_date":"2024/03/01 00:00:00"}],
                                "paging":{"total_record_num":6,"current_page_num":1,"total_page":2}}
                                """))
                .andExpect(jsonPath("$.note_list[0].s3_key").doesNotExist())
                .andExpect(
                        jsonPath("$.note_list[0].seq_root_login_info_id").doesNotExist());
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(search).findBySeqLoginId(eq(42L), selection.capture());
        assertEquals(5L, selection.getValue().getPageable().getOffset());
    }

    /**
     * 本文の読み込み失敗時には保存先や取得途中のメモを返さない。
     *
     * @throws Exception
     *     HTTP要求の実行に失敗した場合
     */
    @Test
    void hidesStorageFailureAndStopsPaging() throws Exception {
        var properties = mock(ApplicationProperties.class);
        when(properties.notePage()).thenReturn(5);
        var search = mock(RootUserNoteInfoSearchService.class);
        var storage = mock(AwsS3Component.class);
        var slack = mock(SlackApiComponent.class);
        var note = new RootUserNoteInfo();
        note.setS3Key("note/42/private.txt");
        when(search.findBySeqLoginId(eq(42L), any(SelectOption.class)))
                .thenReturn(List.of(note));
        var stream = mock(InputStream.class);
        when(stream.read(any(byte[].class), anyInt(), anyInt()))
                .thenThrow(new IOException(note.getS3Key()));
        when(storage.getS3ObjectByKey(note.getS3Key())).thenReturn(stream);
        var mvc = MockMvcBuilders.standaloneSetup(
                new NoteListApiController(properties, slack,
                        new NoteServiceTestFactory(null, search, storage, slack).list())).build();

        mvc.perform(get("/api/root/note").param("seq_login_id", "42"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"result":"1","errors":[{"message":"application error."}]}
                        """, JsonCompareMode.STRICT));
        verify(stream, atLeastOnce()).close();
        verify(search, never()).countBySeqLoginId(any());
        verify(slack).sendError(eq(ContentType.ROOT), any(BusinessException.class));
    }

    /**
     * 対象ユーザに限定した検索条件と有効件数が、メモ一覧および総ページ数に使われることを確認する。
     *
     * @param loginId
     *     メモ一覧を取得する管理者サイトユーザログイン情報ID
     * @param activeCount
     *     対象ユーザの未削除メモの件数
     * @param expectedPages
     *     1 ページ 5 件で計算した総ページ数
     * @throws Exception
     *     メモ一覧の取得処理に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "42,0,0", "42,7,2", "99,3,1" })
    void pagingUsesTheSameOwnerAsTheList(Long loginId, long activeCount,
            long expectedPages) throws Exception {
        RootUserNoteInfoSearchService search = mock(RootUserNoteInfoSearchService.class);
        when(search.findBySeqLoginId(eq(loginId), any(SelectOption.class)))
                .thenReturn(List.of());
        when(search.countBySeqLoginId(loginId)).thenReturn(activeCount);
        // 他ユーザや削除済みを含む総件数を使うと、応答のページ数が変わる。
        when(search.countBySeqLoginId(isNull())).thenReturn(99L);

        ApplicationProperties properties = mock(ApplicationProperties.class);
        when(properties.notePage()).thenReturn(5);
        NoteListApiController controller =
                new NoteListApiController(properties, null,
                        new NoteServiceTestFactory(null, search, null, null).list());

        var response = controller.index(new NoteListApiRequest(), loginId, 0);
        var body = response.getBody();
        assertNotNull(body);
        assertAll(
                () -> assertEquals(200, response.getStatusCode().value()),
                () -> assertTrue(body.getNoteList().isEmpty()),
                () -> assertEquals(activeCount, body.getPaging().getTotalRecordNum()),
                () -> assertEquals(expectedPages, body.getPaging().getTotalPage()),
                () -> assertEquals(5, body.getPaging().getRecordPerPage()));

        ArgumentCaptor<SelectOption> selection = ArgumentCaptor
                .forClass(SelectOption.class);
        verify(search).findBySeqLoginId(eq(loginId), selection.capture());
        assertEquals("SEQ_ROOT_USER_NOTE_INFO_ID DESC",
                selection.getValue().getOrderBy());
        assertEquals(5, selection.getValue().getPageable().getPageSize());
        verify(search).countBySeqLoginId(loginId);
        verify(search, never()).countBySeqLoginId(isNull());
    }
}
