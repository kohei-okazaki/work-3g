package jp.co.ha.business.db.crud.delete.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import jp.co.ha.business.db.crud.delete.NewsInfoDeleteService;
import jp.co.ha.business.db.crud.delete.RootUserRoleDetailMtDeleteService;
import jp.co.ha.db.entity.NewsInfoKey;
import jp.co.ha.db.mapper.NewsInfoMapper;
import jp.co.ha.db.mapper.RootUserRoleDetailMtMapper;

/**
 * 削除サービスが削除対象を指定された識別子に限定することを検証する。
 *
 * @version 1.0.0
 */
public class DeleteServicesTest {

    /**
     * お知らせの削除では指定されたお知らせIDを主キーとして渡すことを検証する。
     */
    @Test
    void deletesNewsByPrimaryKey() {
        NewsInfoMapper mapper = mock(NewsInfoMapper.class);
        NewsInfoDeleteService service = new NewsInfoDeleteServiceImpl(mapper);

        service.delete(31L);

        ArgumentCaptor<NewsInfoKey> key = ArgumentCaptor.forClass(NewsInfoKey.class);
        verify(mapper).deleteByPrimaryKey(key.capture());
        assertEquals(31L, key.getValue().getSeqNewsInfoId());
    }

    /**
     * 権限明細の削除では指定されたユーザの権限管理IDを検索条件に使うことを検証する。
     */
    @Test
    void deletesRoleDetailsByRoleManagementId() {
        RootUserRoleDetailMtMapper mapper = mock(RootUserRoleDetailMtMapper.class);
        RootUserRoleDetailMtDeleteService service = new RootUserRoleDetailMtDeleteServiceImpl(mapper);

        service.deleteByUser(31L);

        verify(mapper).deleteByRoleManagementId(31L);
    }

    /** 権限管理IDがない場合は削除を実行しない。 */
    @Test
    void rejectsMissingRoleManagementId() {
        var mapper = mock(RootUserRoleDetailMtMapper.class);
        var service = new RootUserRoleDetailMtDeleteServiceImpl(mapper);

        assertThrows(IllegalArgumentException.class, () -> service.deleteByUser(null));
        verifyNoInteractions(mapper);
    }
}
