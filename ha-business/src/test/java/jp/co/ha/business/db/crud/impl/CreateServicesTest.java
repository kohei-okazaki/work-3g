package jp.co.ha.business.db.crud.impl;

import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import jp.co.ha.business.db.crud.ApiLogCreateService;
import jp.co.ha.business.db.crud.DashboardUserRecoveryCreateService;
import jp.co.ha.business.db.crud.HealthInfoFileSettingWriteService;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.db.crud.InquiryManagementWriteService;
import jp.co.ha.business.db.crud.NewsInfoWriteService;
import jp.co.ha.business.db.crud.RootLoginInfoWriteService;
import jp.co.ha.business.db.crud.RootUserNoteInfoWriteService;
import jp.co.ha.business.db.crud.RootUserRoleDetailMtWriteService;
import jp.co.ha.business.db.crud.RootUserRoleMngMtCreateService;
import jp.co.ha.business.db.crud.UserHealthGoalWriteService;
import jp.co.ha.business.db.crud.DashboardUserInfoWriteService;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.RootUserRoleMngMt;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.InquiryManagementMapper;
import jp.co.ha.db.mapper.NewsInfoMapper;
import jp.co.ha.db.mapper.RootLoginInfoMapper;
import jp.co.ha.db.mapper.RootUserNoteInfoMapper;
import jp.co.ha.db.mapper.RootUserRoleDetailMtMapper;
import jp.co.ha.db.mapper.RootUserRoleMngMtMapper;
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
        ApiLogCreateService service = new ApiLogCreateServiceImpl(mapper);
        ApiLog entity = new ApiLog();
        entity.setSeqApiLogId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 健康情報を健康情報IDとともに登録することを検証する。
     */
    @Test
    void createsHealthInfo() {
        HealthInfoMapper mapper = mock(HealthInfoMapper.class);
        HealthInfoWriteService service = new HealthInfoWriteServiceImpl(mapper);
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
        HealthInfoFileSettingWriteService service = new HealthInfoFileSettingWriteServiceImpl(
                mapper);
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
        InquiryManagementWriteService service = new InquiryManagementWriteServiceImpl(
                mapper);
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
        NewsInfoWriteService service = new NewsInfoWriteServiceImpl(mapper);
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
        RootLoginInfoWriteService service = new RootLoginInfoWriteServiceImpl(mapper);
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
        RootUserNoteInfoWriteService service = new RootUserNoteInfoWriteServiceImpl(
                mapper);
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
        RootUserRoleDetailMtWriteService service = new RootUserRoleDetailMtWriteServiceImpl(
                mapper);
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
        RootUserRoleMngMtCreateService service = new RootUserRoleMngMtCreateServiceImpl(
                mapper);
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
        DashboardUserInfoMapper mapper = mock(DashboardUserInfoMapper.class);
        DashboardUserInfoWriteService service = new DashboardUserInfoWriteServiceImpl(mapper);
        DashboardUserInfo entity = new DashboardUserInfo();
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
        UserHealthGoalWriteService service = new UserHealthGoalWriteServiceImpl(mapper);
        UserHealthGoal entity = new UserHealthGoal();
        entity.setSeqHealthGoalId(17L);

        service.create(entity);

        verify(mapper).insert(entity);
    }

    /**
     * 回復トークンのダイジェストと発行時の利用者情報を登録することを検証する。
     */
    @Test
    void createsUserRecoveryToken() {
        UserRecoveryTokenMapper mapper = mock(UserRecoveryTokenMapper.class);
        DashboardUserRecoveryCreateService service = new DashboardUserRecoveryCreateServiceImpl(mapper, null, null);
        byte[] digest = new byte[32];
        LocalDateTime issuedAt = LocalDateTime.of(2030, 1, 2, 12, 0);

        service.insertToken(17L, digest, 2L, "fingerprint", issuedAt);

        verify(mapper).insertToken(17L, digest, 2L, "fingerprint", issuedAt);
    }

    /**
     * 一括登録では健康情報を入力順に1件ずつ保存することを検証する。
     */
    @Test
    void createsHealthInfoInInputOrder() {
        HealthInfoMapper mapper = mock(HealthInfoMapper.class);
        HealthInfoWriteService service = new HealthInfoWriteServiceImpl(mapper);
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
        HealthInfoWriteService service = new HealthInfoWriteServiceImpl(mapper);

        service.create(List.of());

        verifyNoInteractions(mapper);
    }
}
