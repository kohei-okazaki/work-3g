package jp.co.ha.business.db.crud.read.impl;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.UserRecoveryTokenSearchService;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.UserRecoveryToken;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * ユーザ回復トークン検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class UserRecoveryTokenSearchServiceImpl
        implements UserRecoveryTokenSearchService {

    /** ユーザ回復トークン情報Mapper */
    private final UserRecoveryTokenMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     ユーザ回復トークン情報Mapper
     */
    UserRecoveryTokenSearchServiceImpl(UserRecoveryTokenMapper mapper) {
        this.mapper = mapper;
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
