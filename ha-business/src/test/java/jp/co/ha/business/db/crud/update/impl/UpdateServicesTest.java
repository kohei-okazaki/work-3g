package jp.co.ha.business.db.crud.update.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.db.crud.update.HealthInfoUpdateService;
import jp.co.ha.business.db.crud.update.HealthInfoFileSettingUpdateService;
import jp.co.ha.business.db.crud.update.InquiryManagementUpdateService;
import jp.co.ha.business.db.crud.update.NewsInfoUpdateService;
import jp.co.ha.business.db.crud.update.RootLoginInfoUpdateService;
import jp.co.ha.business.db.crud.update.RootUserNoteInfoUpdateService;
import jp.co.ha.business.db.crud.update.UserUpdateService;
import jp.co.ha.business.db.crud.update.UserHealthGoalUpdateService;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoExample;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.NewsInfoExample;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootLoginInfoExample;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;
import jp.co.ha.db.mapper.InquiryManagementMapper;
import jp.co.ha.db.mapper.NewsInfoMapper;
import jp.co.ha.db.mapper.RootLoginInfoMapper;
import jp.co.ha.db.mapper.RootUserNoteInfoMapper;
import jp.co.ha.db.mapper.UserMapper;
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
        HealthInfoUpdateService service = new HealthInfoUpdateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        HealthInfo entity = new HealthInfo();
        entity.setSeqHealthInfoId(31L);

        service.update(entity);

        ArgumentCaptor<HealthInfoExample> example = ArgumentCaptor.forClass(HealthInfoExample.class);
        verify(mapper).updateByExampleSelective(same(entity), example.capture());
        assertEquals(1, example.getValue().getOredCriteria().size());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(1, criteria.size());
        assertEquals("SEQ_HEALTH_INFO_ID =", criteria.getFirst().getCondition());
        assertEquals(31L, criteria.getFirst().getValue());
    }

    /**
     * 健康情報ファイル設定を主キーで更新することを検証する。
     */
    @Test
    void updatesHealthInfoFileSetting() {
        HealthInfoFileSettingMapper mapper = mock(HealthInfoFileSettingMapper.class);
        HealthInfoFileSettingUpdateService service = new HealthInfoFileSettingUpdateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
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
        InquiryManagementUpdateService service = new InquiryManagementUpdateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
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
        NewsInfoUpdateService service = new NewsInfoUpdateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        NewsInfo entity = new NewsInfo();
        entity.setSeqNewsInfoId(31L);

        service.update(entity);

        ArgumentCaptor<NewsInfoExample> example = ArgumentCaptor.forClass(NewsInfoExample.class);
        verify(mapper).updateByExampleSelective(same(entity), example.capture());
        assertEquals(1, example.getValue().getOredCriteria().size());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(1, criteria.size());
        assertEquals("SEQ_NEWS_INFO_ID =", criteria.getFirst().getCondition());
        assertEquals(31L, criteria.getFirst().getValue());
    }

    /**
     * 管理サイトログイン情報を指定された識別子に限定して部分更新することを検証する。
     */
    @Test
    void updatesRootLoginInfo() {
        RootLoginInfoMapper mapper = mock(RootLoginInfoMapper.class);
        RootLoginInfoUpdateService service = new RootLoginInfoUpdateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        RootLoginInfo entity = new RootLoginInfo();
        entity.setSeqRootLoginInfoId(31L);

        service.update(entity);

        ArgumentCaptor<RootLoginInfoExample> example = ArgumentCaptor.forClass(RootLoginInfoExample.class);
        verify(mapper).updateByExampleSelective(same(entity), example.capture());
        assertEquals(1, example.getValue().getOredCriteria().size());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(1, criteria.size());
        assertEquals("SEQ_ROOT_LOGIN_INFO_ID =", criteria.getFirst().getCondition());
        assertEquals(31L, criteria.getFirst().getValue());
    }

    /**
     * 管理者メモを主キーで部分更新することを検証する。
     */
    @Test
    void updatesRootUserNoteInfo() {
        RootUserNoteInfoMapper mapper = mock(RootUserNoteInfoMapper.class);
        RootUserNoteInfoUpdateService service = new RootUserNoteInfoUpdateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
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
        UserMapper mapper = mock(UserMapper.class);
        UserUpdateService service = new UserUpdateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        User entity = new User();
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
        UserHealthGoalUpdateService service = new UserHealthGoalUpdateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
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
        UserMapper mapper = mock(UserMapper.class);
        UserUpdateService service = new UserUpdateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        User entity = new User();
        entity.setSeqUserId(31L);
        entity.setRemarks("updated");

        service.updateById(entity);

        verify(mapper).updateByPrimaryKeySelective(entity);
    }
}
