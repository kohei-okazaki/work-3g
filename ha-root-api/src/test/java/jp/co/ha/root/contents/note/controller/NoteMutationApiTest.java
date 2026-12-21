package jp.co.ha.root.contents.note.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.RootUserNoteInfoSearchService;
import jp.co.ha.business.db.crud.RootUserNoteInfoWriteService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.root.contents.note.request.NoteDeleteApiRequest;
import jp.co.ha.root.contents.note.request.NoteEditApiRequest;
import jp.co.ha.root.contents.note.request.NoteEntryApiRequest;
import jp.co.ha.root.contents.note.service.impl.NoteServiceTestFactory;
import jp.co.ha.root.type.RootApiResult;

/**
 * メモの登録、編集、論理削除における管理者情報と本文の扱いを検証する。
 *
 * @version 1.0.0
 */
public class NoteMutationApiTest {

    /**
     * 本文を保管したキーをDBにも保存し、受付IDと同じキーをSlackへ通知する。
     *
     * @throws BaseException
     *     本文の保管処理に失敗した場合
     */
    @Test
    void storesNoteBodyAndPersistsTheSameKey() throws BaseException {
        AwsS3Component s3 = mock(AwsS3Component.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        RootUserNoteInfoWriteService create = mock(RootUserNoteInfoWriteService.class);
        doAnswer(invocation -> {
            RootUserNoteInfo entity = invocation.getArgument(0);
            entity.setSeqRootUserNoteInfoId(54L);
            return null;
        }).when(create).create(any(RootUserNoteInfo.class));
        NoteEntryApiController controller =
                new NoteEntryApiController(null, slack,
                        new NoteServiceTestFactory(create, null, s3, slack).entry());
        NoteEntryApiRequest request = new NoteEntryApiRequest();
        request.setSeqRootLoginInfoId(42L);
        request.setTitle("引き継ぎ");
        request.setDetail("fixture note");

        var response = controller.entry(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var key = ArgumentCaptor.forClass(String.class);
        var persisted = ArgumentCaptor.forClass(RootUserNoteInfo.class);
        var actions = inOrder(s3, create, slack);
        actions.verify(s3).putFile(key.capture(), eq("fixture note"));
        actions.verify(create).create(persisted.capture());
        assertTrue(key.getValue().startsWith(AwsS3Key.NOTE_FILE.getValue() + "/42/"));
        assertTrue(key.getValue().endsWith(".txt"));
        assertEquals(key.getValue(), persisted.getValue().getS3Key());
        assertEquals(42L, persisted.getValue().getSeqRootLoginInfoId());
        assertEquals("引き継ぎ", persisted.getValue().getTitle());
        assertFalse(persisted.getValue().getDeleteFlag());
        actions.verify(slack).sendFile(eq(ContentType.ROOT), any(byte[].class),
                eq(key.getValue()),
                eq("メモ登録"), eq("メモ情報ID=54, S3キー=" + key.getValue() + "を登録."));
    }

    /**
     * メモ登録時には複数バイトの文字を含めたUTF-8バイト数で上限を判定する。
     *
     * @param count
     *     27バイトの日本語の後に追加するASCII文字数
     * @param expectedStatus
     *     文字数に応じて返すHTTPステータス
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "2,200", "3,200", "4,400" })
    void appliesNoteTitleUtf8LimitBeforeStoringBody(int count, int expectedStatus)
            throws Exception {
        AwsS3Component s3 = mock(AwsS3Component.class);
        RootUserNoteInfoWriteService create = mock(RootUserNoteInfoWriteService.class);
        NoteEntryApiController controller =
                new NoteEntryApiController(null, mock(SlackApiComponent.class),
                        new NoteServiceTestFactory(create, null, s3, mock(SlackApiComponent.class)).entry());
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        String title = "あ".repeat(9) + "a".repeat(count);

        var response = mvc.perform(post("/api/root/note")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"seq_login_id":42,"title":"%s","detail":"fixture note"}
                        """.formatted(title)))
                .andExpect(status().is(expectedStatus));

        if (expectedStatus == 400) {
            response.andExpect(jsonPath("$.result").value("1"))
                    .andExpect(jsonPath("$.errors[0].message")
                            .value("title must be at most 30 UTF-8 bytes"));
            verifyNoInteractions(s3, create);
        } else {
            response.andExpect(jsonPath("$.result").value("0"));
            var persisted = ArgumentCaptor.forClass(RootUserNoteInfo.class);
            verify(create).create(persisted.capture());
            assertEquals(title, persisted.getValue().getTitle());
            verify(s3).putFile(any(String.class), eq("fixture note"));
        }
    }

    /**
     * メモ編集で補助文字を含む件名のUTF-8バイト数を検証し、超過時は検索も更新も行わない。
     *
     * @param suffix
     *     28バイトの補助文字列に追加する文字列
     * @param expectedStatus
     *     29・30バイトなら成功、31・32バイトなら入力エラー
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "a, 200", "ab, 200", "あ, 400", "😀, 400" })
    void checksUtf8TitleBeforeEditingNote(String suffix, int expectedStatus) throws Exception {
        var search = mock(RootUserNoteInfoSearchService.class);
        var update = mock(RootUserNoteInfoWriteService.class);
        var s3 = mock(AwsS3Component.class);
        var controller =
                new NoteEditApiController(null, mock(SlackApiComponent.class),
                        new NoteServiceTestFactory(update, search, s3, mock(SlackApiComponent.class)).edit());
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();

        var existing = new RootUserNoteInfo();
        existing.setSeqRootLoginInfoId(42L);
        existing.setS3Key("notes/existing.txt");
        when(search.findById(54L)).thenReturn(Optional.of(existing));
        String title = "😀".repeat(7) + suffix;

        var response = mvc.perform(put("/api/root/note/54").principal(() -> "42")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title":"%s","detail":"fixture note"}
                        """.formatted(title)))
                .andExpect(status().is(expectedStatus));

        if (expectedStatus == 400) {
            response.andExpect(jsonPath("$.result").value("1"))
                    .andExpect(jsonPath("$.errors[0].message")
                            .value("title must be at most 30 UTF-8 bytes"));
            verifyNoInteractions(search, s3, update);
        } else {
            response.andExpect(jsonPath("$.result").value("0"));
            var persisted = ArgumentCaptor.forClass(RootUserNoteInfo.class);
            verify(update).updateById(persisted.capture());
            assertEquals(title, persisted.getValue().getTitle());
            verify(s3).putFile("notes/existing.txt", "fixture note");
        }
    }

    /**
     * メモの既存キーを保ったままタイトルと本文を更新する。
     *
     * @throws BaseException
     *     本文の更新処理に失敗した場合
     */
    @Test
    void editsNoteWithoutChangingItsKey() throws BaseException {
        RootUserNoteInfoSearchService search = mock(RootUserNoteInfoSearchService.class);
        RootUserNoteInfoWriteService update = mock(RootUserNoteInfoWriteService.class);
        AwsS3Component s3 = mock(AwsS3Component.class);
        RootUserNoteInfo existing = new RootUserNoteInfo();
        existing.setSeqRootLoginInfoId(42L);
        existing.setS3Key("notes/existing.txt");
        when(search.findById(54L)).thenReturn(Optional.of(existing));
        NoteEditApiController controller =
                new NoteEditApiController(null, mock(SlackApiComponent.class),
                        new NoteServiceTestFactory(update, search, s3, mock(SlackApiComponent.class)).edit());
        NoteEditApiRequest request = new NoteEditApiRequest();
        request.setTitle("新タイトル");
        request.setDetail("new detail");

        var response = controller.edit(54L, request, () -> "42");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var persisted = ArgumentCaptor.forClass(RootUserNoteInfo.class);
        verify(update).updateById(persisted.capture());
        assertEquals(54L, persisted.getValue().getSeqRootUserNoteInfoId());
        assertEquals("新タイトル", persisted.getValue().getTitle());
        verify(s3).putFile("notes/existing.txt", "new detail");
    }

    /**
     * 更新対象が見つからないときは本文やDBに書き込まない。
     *
     * @throws BaseException
     *     本文の更新処理に失敗した場合
     */
    @Test
    void rejectsMissingNoteBeforeEditing() throws BaseException {
        RootUserNoteInfoSearchService search = mock(RootUserNoteInfoSearchService.class);
        when(search.findById(54L)).thenReturn(Optional.empty());
        RootUserNoteInfoWriteService update = mock(RootUserNoteInfoWriteService.class);
        AwsS3Component s3 = mock(AwsS3Component.class);
        NoteEditApiController controller =
                new NoteEditApiController(null, null,
                        new NoteServiceTestFactory(update, search, s3, null).edit());

        var response = controller.edit(54L, new NoteEditApiRequest(), () -> "42");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("note_info is not found",
                response.getBody().getErrorList().getFirst().getMessage());
        verifyNoInteractions(s3, update);
    }

    /**
     * 削除フラグを更新し、メモユーザ情報IDをSlackに通知する。
     */
    @Test
    void marksNoteAsDeletedBeforeNotifying() {
        RootUserNoteInfoSearchService search = mock(RootUserNoteInfoSearchService.class);
        RootUserNoteInfoWriteService update = mock(RootUserNoteInfoWriteService.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        RootUserNoteInfo existing = new RootUserNoteInfo();
        existing.setSeqRootLoginInfoId(42L);
        existing.setSeqRootUserNoteInfoId(54L);
        existing.setS3Key("notes/existing.txt");
        existing.setDeleteFlag(false);
        when(search.findById(54L)).thenReturn(Optional.of(existing));
        NoteDeleteApiController controller =
                new NoteDeleteApiController(null, slack,
                        new NoteServiceTestFactory(update, search, null, slack).delete());

        var response = controller.delete(new NoteDeleteApiRequest(), 54L, () -> "42");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        assertTrue(existing.getDeleteFlag());
        var actions = inOrder(update, slack);
        actions.verify(update).updateById(existing);
        actions.verify(slack).send(ContentType.ROOT,
                "メモ情報ID=54, S3キー=notes/existing.txtを削除.");
    }
}
