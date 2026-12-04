package jp.co.ha.business.db.crud.delete.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.db.crud.delete.NewsInfoDeleteService;
import jp.co.ha.business.db.crud.delete.RootUserRoleDetailMtDeleteService;
import jp.co.ha.db.entity.NewsInfoKey;
import jp.co.ha.db.entity.RootUserRoleDetailMtExample;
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
        NewsInfoDeleteService service = new NewsInfoDeleteServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);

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
        RootUserRoleDetailMtDeleteService service = new RootUserRoleDetailMtDeleteServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);

        service.deleteByUser(31L);

        ArgumentCaptor<RootUserRoleDetailMtExample> example = ArgumentCaptor
                .forClass(RootUserRoleDetailMtExample.class);
        verify(mapper).deleteByExample(example.capture());
        assertEquals(1, example.getValue().getOredCriteria().size());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(1, criteria.size());
        assertEquals("SEQ_ROOT_USER_ROLE_MNG_MT_ID =", criteria.getFirst().getCondition());
        assertEquals(31L, criteria.getFirst().getValue());
    }
}
