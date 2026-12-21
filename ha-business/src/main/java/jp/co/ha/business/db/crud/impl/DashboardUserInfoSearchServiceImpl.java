package jp.co.ha.business.db.crud.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * ダッシュボード利用者の検索と集計を行い、メールアドレスは暗号化して照合する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserInfoSearchServiceImpl implements DashboardUserInfoSearchService {

    /** メールアドレスを検索条件に設定する際に使うAES暗号化処理 */
    private final Crypter crypter;
    /** ユーザ情報Mapper */
    private final DashboardUserInfoMapper dashboardUserInfoMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param crypter
     *     メールアドレスを検索条件に設定する際に使うAES暗号化処理
     * @param dashboardUserInfoMapper
     *     ユーザ情報Mapper
     */
    DashboardUserInfoSearchServiceImpl(@Qualifier("aesCrypter") Crypter crypter,
            DashboardUserInfoMapper dashboardUserInfoMapper) {
        this.crypter = crypter;
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<DashboardUserInfo> findById(Long seqUserId) {
        if (seqUserId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(dashboardUserInfoMapper.findActiveById(seqUserId));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<DashboardUserInfo> findApiUsableById(Long seqUserId) {
        return Optional.ofNullable(dashboardUserInfoMapper.findApiUsableById(seqUserId,
                DateTimeUtil.getSysDate().toLocalDate()));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<CompositeUser> findWithSettingsById(Long seqUserId) {
        return Optional.ofNullable(dashboardUserInfoMapper.findActiveDetail(seqUserId));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<DashboardUserInfo> findByMailAddress(String mailAddress) {
        return Optional.ofNullable(dashboardUserInfoMapper.findActiveByMailAddress(crypter.encrypt(mailAddress)));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public boolean existsByMailAddress(String mailAddress) {
        return dashboardUserInfoMapper.countActiveByMailAddress(crypter.encrypt(mailAddress)) > 0;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeUser> findAll(SelectOption selectOption) {
        return dashboardUserInfoMapper.findActiveDetails(selectOption);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeMonthlyRegData> findMonthly(LocalDateTime from,
            LocalDateTime to) {
        return dashboardUserInfoMapper.selectUserByRegDate(from, to);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long countBySeqUserId(Long seqUserId) {
        return dashboardUserInfoMapper.countActive(seqUserId);
    }

}
