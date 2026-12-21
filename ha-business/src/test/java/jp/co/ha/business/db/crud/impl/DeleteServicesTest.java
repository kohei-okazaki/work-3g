package jp.co.ha.business.db.crud.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.db.crud.NewsInfoWriteService;
import jp.co.ha.business.db.crud.RootUserRoleDetailMtWriteService;
import jp.co.ha.db.mapper.NewsInfoMapper;
import jp.co.ha.db.mapper.RootUserRoleDetailMtMapper;

/**
 * 削除サービスが削除対象を指定された識別子に限定することを検証する。
 *
 * @version 1.0.0
 */
public class DeleteServicesTest {

    /**
     * お知らせの削除では指定されたお知らせ情報IDを主キーとして渡すことを検証する。
     */
    @Test
    void deletesNewsByPrimaryKey() {
        NewsInfoMapper mapper = mock(NewsInfoMapper.class);
        NewsInfoWriteService service = new NewsInfoWriteServiceImpl(mapper);

        service.delete(31L);

        verify(mapper).deleteByPrimaryKey(31L);
    }

    /**
     * 権限明細の削除では指定した管理者サイトユーザ権限管理マスタIDを検索条件に使うことを検証する。
     */
    @Test
    void deletesRoleDetailsByRoleManagementId() {
        RootUserRoleDetailMtMapper mapper = mock(RootUserRoleDetailMtMapper.class);
        RootUserRoleDetailMtWriteService service = new RootUserRoleDetailMtWriteServiceImpl(mapper);

        service.deleteByRoleManagementId(31L);

        verify(mapper).deleteByRoleManagementId(31L);
    }

    /** 管理者サイトユーザ権限管理マスタIDがない場合は削除を実行しない。 */
    @Test
    void rejectsMissingRoleManagementId() {
        var mapper = mock(RootUserRoleDetailMtMapper.class);
        var service = new RootUserRoleDetailMtWriteServiceImpl(mapper);

        assertThrows(IllegalArgumentException.class, () -> service.deleteByRoleManagementId(null));
        verifyNoInteractions(mapper);
    }
}
