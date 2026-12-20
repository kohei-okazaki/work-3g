package jp.co.ha.business.db.crud.impl;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.UserRecoveryTokenService;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.UserRecoveryToken;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 利用者の回復トークンの登録と有効期限付き検索を担当する。
 *
 * @version 1.0.0
 */
@Service
public class UserRecoveryTokenServiceImpl
        implements UserRecoveryTokenService {

    /** ユーザ回復トークンMapper */
    private final UserRecoveryTokenMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     ユーザ回復トークンMapper
     */
    UserRecoveryTokenServiceImpl(UserRecoveryTokenMapper mapper) {
        this.mapper = mapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(UserRecoveryToken entity) {
        mapper.insert(entity);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<UserRecoveryToken> findBySeqUserIdAndTokenAndValidTokenCreateDate(
            Long seqUserId, String token) {
        return Optional.ofNullable(mapper.findActiveByUserAndToken(seqUserId, token, getTargetTokenDate()));
    }

    /**
     * 検索対象(システム日時 - 1時間)のトークン作成日時を取得
     *
     * @return 検索対象のトークン作成日時
     */
    private static LocalDateTime getTargetTokenDate() {
        LocalDateTime sysdate = DateTimeUtil.getSysDate();
        sysdate = sysdate.minusHours(1);
        return sysdate;
    }
}
