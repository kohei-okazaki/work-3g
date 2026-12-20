package jp.co.ha.business.note.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.db.crud.RootUserNoteInfoSearchService;
import jp.co.ha.business.db.crud.RootUserNoteInfoWriteService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.db.entity.RootUserNoteInfo;

/**
 * ノートの永続化順序と欠落時の副作用の回帰テスト。
 *
 * @version 1.0.0
 */
public class NoteManagementServiceTest {

    /**
     * 本文を保存したキーで管理情報を作成し、採番後に通知する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void persistsBodyBeforePublishing() throws Exception {
        var create = mock(RootUserNoteInfoWriteService.class);
        var storage = mock(AwsS3Component.class);
        var slack = mock(SlackApiComponent.class);
        var notes = new NoteManagementServiceImpl(create, null, storage, slack);
        doAnswer(call -> {
            call.getArgument(0, RootUserNoteInfo.class).setSeqRootUserNoteInfoId(54L);
            return null;
        }).when(create).create(any());
        notes.create(42L, "確認", "本文");
        var entity = ArgumentCaptor.forClass(RootUserNoteInfo.class);
        var key = ArgumentCaptor.forClass(String.class);
        var order = inOrder(storage, create, slack);
        order.verify(storage).putFile(key.capture(), eq("本文"));
        order.verify(create).create(entity.capture());
        order.verify(slack).sendFile(any(), any(byte[].class), eq(key.getValue()),
                eq("メモ登録"), contains("54"));
        assertEquals(key.getValue(), entity.getValue().getS3Key());
        assertEquals(42L, entity.getValue().getSeqRootLoginInfoId());
        assertEquals("確認", entity.getValue().getTitle());
        assertFalse(entity.getValue().getDeleteFlag());
    }

    /**
     * 同じキーを編集し削除は論理削除に限定する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void editsAndDeletesOnlyExistingNotes() throws Exception {
        var search = mock(RootUserNoteInfoSearchService.class);
        var update = mock(RootUserNoteInfoWriteService.class);
        var storage = mock(AwsS3Component.class);
        var slack = mock(SlackApiComponent.class);
        var notes = new NoteManagementServiceImpl(update, search, storage, slack);
        assertFalse(notes.edit(42L, 3L, "変更", "本文"));
        assertFalse(notes.delete(42L, 3L));
        verifyNoInteractions(update, storage, slack);
        var note = new RootUserNoteInfo();
        note.setS3Key("notes/sample");
        when(search.findById(3L)).thenReturn(Optional.of(note));
        note.setSeqRootLoginInfoId(42L);
        assertFalse(notes.edit(99L, 3L, "変更", "本文"));
        assertFalse(notes.delete(99L, 3L));
        verifyNoInteractions(update, storage, slack);
        assertTrue(notes.edit(42L, 3L, "変更", "本文"));
        var order = inOrder(update, storage, slack);
        order.verify(update).updateById(argThat(row -> "変更".equals(row.getTitle())));
        order.verify(storage).putFile("notes/sample", "本文");
        order.verify(slack).sendFile(any(), any(byte[].class), eq("notes/sample"),
                eq("メモ編集"), contains("3"));
        assertTrue(notes.delete(42L, 3L));
        order.verify(update).updateById(note);
        assertTrue(note.getDeleteFlag());
        order.verify(slack).send(any(), contains("削除"));
        verifyNoMoreInteractions(storage);
    }

    /**
     * 指定管理者のページと本文を取得する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void readsNoteForPage() throws Exception {
        var search = mock(RootUserNoteInfoSearchService.class);
        var storage = mock(AwsS3Component.class);
        var notes = new NoteManagementServiceImpl(null, search, storage, null);
        var note = new RootUserNoteInfo();
        note.setS3Key("notes/sample");
        when(search.findBySeqLoginId(7L, null)).thenReturn(List.of(note));
        when(search.countBySeqLoginId(7L)).thenReturn(3L);
        when(storage.getS3ObjectByKey("notes/sample")).thenReturn(
                new ByteArrayInputStream("a\nb".getBytes(StandardCharsets.UTF_8)));
        assertEquals(3L, notes.count(7L));
        assertEquals("ab", notes.detail(notes.find(7L, null).getFirst()));
    }

}
