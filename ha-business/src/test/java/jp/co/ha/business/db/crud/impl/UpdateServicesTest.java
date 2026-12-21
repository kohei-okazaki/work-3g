package jp.co.ha.business.db.crud.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.db.crud.HealthInfoFileSettingWriteService;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.db.crud.InquiryManagementWriteService;
import jp.co.ha.business.db.crud.NewsInfoWriteService;
import jp.co.ha.business.db.crud.RootLoginInfoWriteService;
import jp.co.ha.business.db.crud.RootUserNoteInfoWriteService;
import jp.co.ha.business.db.crud.UserHealthGoalWriteService;
import jp.co.ha.business.db.crud.DashboardUserInfoWriteService;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.InquiryManagementMapper;
import jp.co.ha.db.mapper.NewsInfoMapper;
import jp.co.ha.db.mapper.RootLoginInfoMapper;
import jp.co.ha.db.mapper.RootUserNoteInfoMapper;
import jp.co.ha.db.mapper.UserHealthGoalMapper;

/**
 * 各更新サービスが対象レコードを絞り込み、更新範囲をマッパーに伝えることを検証する。
 *
 * @version 1.0.0
 */
public class UpdateServicesTest {

    /**
     * 健康情報を指定された識別子に限定して部分更新することを検証する。
     */
    @Test
    void updatesHealthInfo() {
        HealthInfoMapper mapper = mock(HealthInfoMapper.class);
        HealthInfoWriteService service = new HealthInfoWriteServiceImpl(mapper);
        HealthInfo entity = new HealthInfo();
        entity.setSeqHealthInfoId(31L);

        service.update(entity);

        verify(mapper).updateByPrimaryKeySelective(same(entity));
        assertEquals(31L, entity.getSeqHealthInfoId());
    }

    /** 主キー未指定の更新をDBアクセス前に拒否する。 */
    @Test
    void rejectsMissingHealthInfoId() {
        var mapper = mock(HealthInfoMapper.class);
        var service = new HealthInfoWriteServiceImpl(mapper);

        assertThrows(IllegalArgumentException.class, () -> service.update(null));
        assertThrows(IllegalArgumentException.class, () -> service.update(new HealthInfo()));
        verifyNoInteractions(mapper);
    }

    /**
     * 健康情報ファイル設定を主キーで更新することを検証する。
     */
    @Test
    void updatesHealthInfoFileSetting() {
        HealthInfoFileSettingMapper mapper = mock(HealthInfoFileSettingMapper.class);
        HealthInfoFileSettingWriteService service = new HealthInfoFileSettingWriteServiceImpl(mapper);
        HealthInfoFileSetting entity = new HealthInfoFileSetting();
        entity.setSeqUserId(31L);

        service.update(entity);

        verify(mapper).updateByPrimaryKey(entity);
    }

    /**
     * 問い合わせ管理情報を主キーで部分更新することを検証する。
     */
    @Test
    void updatesInquiryManagement() {
        InquiryManagementMapper mapper = mock(InquiryManagementMapper.class);
        InquiryManagementWriteService service = new InquiryManagementWriteServiceImpl(mapper);
        InquiryManagement entity = new InquiryManagement();
        entity.setSeqInquiryMngId(31L);

        service.updateStatusById(entity);

        verify(mapper).updateByPrimaryKeySelective(entity);
    }

    /**
     * お知らせを指定された識別子に限定して部分更新することを検証する。
     */
    @Test
    void updatesNewsInfo() {
        NewsInfoMapper mapper = mock(NewsInfoMapper.class);
        NewsInfoWriteService service = new NewsInfoWriteServiceImpl(mapper);
        NewsInfo entity = new NewsInfo();
        entity.setSeqNewsInfoId(31L);

        service.update(entity);

        verify(mapper).updateByPrimaryKeySelective(same(entity));
        assertEquals(31L, entity.getSeqNewsInfoId());
    }

    /** 主キー未指定の更新をDBアクセス前に拒否する。 */
    @Test
    void rejectsMissingNewsInfoId() {
        var mapper = mock(NewsInfoMapper.class);
        var service = new NewsInfoWriteServiceImpl(mapper);

        assertThrows(IllegalArgumentException.class, () -> service.update(null));
        assertThrows(IllegalArgumentException.class, () -> service.update(new NewsInfo()));
        verifyNoInteractions(mapper);
    }

    /**
     * 管理サイトログイン情報を指定された識別子に限定して部分更新することを検証する。
     */
    @Test
    void updatesRootLoginInfo() {
        RootLoginInfoMapper mapper = mock(RootLoginInfoMapper.class);
        RootLoginInfoWriteService service = new RootLoginInfoWriteServiceImpl(mapper);
        RootLoginInfo entity = new RootLoginInfo();
        entity.setSeqRootLoginInfoId(31L);

        service.update(entity);

        verify(mapper).updateByPrimaryKeySelective(same(entity));
        assertEquals(31L, entity.getSeqRootLoginInfoId());
    }

    /** 主キー未指定の更新をDBアクセス前に拒否する。 */
    @Test
    void rejectsMissingRootLoginInfoId() {
        var mapper = mock(RootLoginInfoMapper.class);
        var service = new RootLoginInfoWriteServiceImpl(mapper);

        assertThrows(IllegalArgumentException.class, () -> service.update(null));
        assertThrows(IllegalArgumentException.class, () -> service.update(new RootLoginInfo()));
        verifyNoInteractions(mapper);
    }

    /**
     * 管理者メモを主キーで部分更新することを検証する。
     */
    @Test
    void updatesRootUserNoteInfo() {
        RootUserNoteInfoMapper mapper = mock(RootUserNoteInfoMapper.class);
        RootUserNoteInfoWriteService service = new RootUserNoteInfoWriteServiceImpl(mapper);
        RootUserNoteInfo entity = new RootUserNoteInfo();
        entity.setSeqRootUserNoteInfoId(31L);

        service.updateById(entity);

        verify(mapper).updateByPrimaryKeySelective(entity);
    }

    /**
     * ユーザ情報を主キーで更新することを検証する。
     */
    @Test
    void updatesUser() {
        DashboardUserInfoMapper mapper = mock(DashboardUserInfoMapper.class);
        DashboardUserInfoWriteService service = new DashboardUserInfoWriteServiceImpl(mapper);
        DashboardUserInfo entity = new DashboardUserInfo();
        entity.setSeqUserId(31L);

        service.update(entity);

        verify(mapper).updateByPrimaryKey(entity);
    }

    /**
     * 健康目標を論理削除として更新することを検証する。
     */
    @Test
    void updatesUserHealthGoal() {
        UserHealthGoalMapper mapper = mock(UserHealthGoalMapper.class);
        UserHealthGoalWriteService service = new UserHealthGoalWriteServiceImpl(mapper);
        UserHealthGoal entity = new UserHealthGoal();
        entity.setSeqHealthGoalId(31L);
        entity.setDeleteFlag(false);

        service.updateDeleteFlag(entity);

        verify(mapper).updateByPrimaryKey(entity);
        assertTrue(entity.getDeleteFlag());
    }

    /**
     * ユーザの項目指定更新では未指定の項目を上書きしないことを検証する。
     */
    @Test
    void updatesOnlySpecifiedUserFields() {
        DashboardUserInfoMapper mapper = mock(DashboardUserInfoMapper.class);
        DashboardUserInfoWriteService service = new DashboardUserInfoWriteServiceImpl(mapper);
        DashboardUserInfo entity = new DashboardUserInfo();
        entity.setSeqUserId(31L);
        entity.setRemarks("updated");

        service.updateSelectiveById(entity);

        verify(mapper).updateByPrimaryKeySelective(entity);
    }
}
