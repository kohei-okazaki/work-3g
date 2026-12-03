package jp.co.ha.business.db.crud.create.impl;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.db.crud.create.ApiLogCreateService;
import jp.co.ha.business.db.crud.create.HealthInfoCreateService;
import jp.co.ha.business.db.crud.create.HealthInfoFileSettingCreateService;
import jp.co.ha.business.db.crud.create.InquiryManagementCreateService;
import jp.co.ha.business.db.crud.create.NewsInfoCreateService;
import jp.co.ha.business.db.crud.create.RootLoginInfoCreateService;
import jp.co.ha.business.db.crud.create.RootUserNoteInfoCreateService;
import jp.co.ha.business.db.crud.create.RootUserRoleDetailMtCreateService;
import jp.co.ha.business.db.crud.create.RootUserRoleMngMtCreateService;
import jp.co.ha.business.db.crud.create.UserCreateService;
import jp.co.ha.business.db.crud.create.UserHealthGoalCreateService;
import jp.co.ha.business.db.crud.create.UserRecoveryTokenCreateService;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.RootUserRoleMngMt;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.entity.UserRecoveryToken;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;
import jp.co.ha.db.mapper.InquiryManagementMapper;
import jp.co.ha.db.mapper.NewsInfoMapper;
import jp.co.ha.db.mapper.RootLoginInfoMapper;
import jp.co.ha.db.mapper.RootUserNoteInfoMapper;
import jp.co.ha.db.mapper.RootUserRoleDetailMtMapper;
import jp.co.ha.db.mapper.RootUserRoleMngMtMapper;
import jp.co.ha.db.mapper.UserMapper;
import jp.co.ha.db.mapper.UserHealthGoalMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 各登録サービスが渡された登録対象を対応するマッパーに引き渡すことを検証する。
 *
 * @version 1.0.0
 */
public class CreateServicesTest {

    /**
     * API通信ログを識別子ごと登録することを検証する。
     */
    @Test
    void createsApiLog() {
        ApiLogMapper mapper = mock(ApiLogMapper.class);
        ApiLogCreateService service = new ApiLogCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ApiLog entity = new ApiLog();
        entity.setSeqApiLogId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 健康情報を識別子ごと登録することを検証する。
     */
    @Test
    void createsHealthInfo() {
        HealthInfoMapper mapper = mock(HealthInfoMapper.class);
        HealthInfoCreateService service = new HealthInfoCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        HealthInfo entity = new HealthInfo();
        entity.setSeqHealthInfoId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 健康情報ファイル設定を識別子ごと登録することを検証する。
     */
    @Test
    void createsHealthInfoFileSetting() {
        HealthInfoFileSettingMapper mapper = mock(HealthInfoFileSettingMapper.class);
        HealthInfoFileSettingCreateService service = new HealthInfoFileSettingCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        HealthInfoFileSetting entity = new HealthInfoFileSetting();
        entity.setSeqUserId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 問い合わせ管理情報を識別子ごと登録することを検証する。
     */
    @Test
    void createsInquiryManagement() {
        InquiryManagementMapper mapper = mock(InquiryManagementMapper.class);
        InquiryManagementCreateService service = new InquiryManagementCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        InquiryManagement entity = new InquiryManagement();
        entity.setSeqInquiryMngId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * お知らせを識別子ごと登録することを検証する。
     */
    @Test
    void createsNewsInfo() {
        NewsInfoMapper mapper = mock(NewsInfoMapper.class);
        NewsInfoCreateService service = new NewsInfoCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        NewsInfo entity = new NewsInfo();
        entity.setSeqNewsInfoId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 管理サイトログイン情報を識別子ごと登録することを検証する。
     */
    @Test
    void createsRootLoginInfo() {
        RootLoginInfoMapper mapper = mock(RootLoginInfoMapper.class);
        RootLoginInfoCreateService service = new RootLoginInfoCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        RootLoginInfo entity = new RootLoginInfo();
        entity.setSeqRootLoginInfoId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 管理者メモを識別子ごと登録することを検証する。
     */
    @Test
    void createsRootUserNoteInfo() {
        RootUserNoteInfoMapper mapper = mock(RootUserNoteInfoMapper.class);
        RootUserNoteInfoCreateService service = new RootUserNoteInfoCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        RootUserNoteInfo entity = new RootUserNoteInfo();
        entity.setSeqRootUserNoteInfoId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 管理者権限の明細を識別子ごと登録することを検証する。
     */
    @Test
    void createsRootUserRoleDetailMt() {
        RootUserRoleDetailMtMapper mapper = mock(RootUserRoleDetailMtMapper.class);
        RootUserRoleDetailMtCreateService service = new RootUserRoleDetailMtCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        RootUserRoleDetailMt entity = new RootUserRoleDetailMt();
        entity.setSeqRootUserRoleDetailMtId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 管理者権限管理情報を識別子ごと登録することを検証する。
     */
    @Test
    void createsRootUserRoleMngMt() {
        RootUserRoleMngMtMapper mapper = mock(RootUserRoleMngMtMapper.class);
        RootUserRoleMngMtCreateService service = new RootUserRoleMngMtCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        RootUserRoleMngMt entity = new RootUserRoleMngMt();
        entity.setSeqRootUserRoleMngMtId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * ユーザ情報を識別子ごと登録することを検証する。
     */
    @Test
    void createsUser() {
        UserMapper mapper = mock(UserMapper.class);
        UserCreateService service = new UserCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        User entity = new User();
        entity.setSeqUserId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 健康目標を識別子ごと登録することを検証する。
     */
    @Test
    void createsUserHealthGoal() {
        UserHealthGoalMapper mapper = mock(UserHealthGoalMapper.class);
        UserHealthGoalCreateService service = new UserHealthGoalCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        UserHealthGoal entity = new UserHealthGoal();
        entity.setSeqHealthGoalId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * ユーザ回復トークンを識別子ごと登録することを検証する。
     */
    @Test
    void createsUserRecoveryToken() {
        UserRecoveryTokenMapper mapper = mock(UserRecoveryTokenMapper.class);
        UserRecoveryTokenCreateService service = new UserRecoveryTokenCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        UserRecoveryToken entity = new UserRecoveryToken();
        entity.setSeqUserId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 一括登録では健康情報を入力順に1件ずつ保存することを検証する。
     */
    @Test
    void createsHealthInfoInInputOrder() {
        HealthInfoMapper mapper = mock(HealthInfoMapper.class);
        HealthInfoCreateService service = new HealthInfoCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        HealthInfo first = new HealthInfo();
        first.setSeqHealthInfoId(21L);
        HealthInfo second = new HealthInfo();
        second.setSeqHealthInfoId(22L);

        service.create(List.of(first, second));

        InOrder order = inOrder(mapper);
        order.verify(mapper).insert(first);
        order.verify(mapper).insert(second);
        order.verifyNoMoreInteractions();
    }

    /**
     * 一括登録の入力が空なら書き込みが発生しないことを検証する。
     */
    @Test
    void skipsEmptyHealthInfoBatch() {
        HealthInfoMapper mapper = mock(HealthInfoMapper.class);
        HealthInfoCreateService service = new HealthInfoCreateServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);

        service.create(List.of());

        verifyNoInteractions(mapper);
    }
}
