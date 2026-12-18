package jp.co.ha.business.db.crud.read.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.UserSearchService;
import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.entity.custom.CompositeMonthlyRegData;
import jp.co.ha.db.entity.custom.CompositeUser;
import jp.co.ha.db.mapper.UserMapper;

/**
 * ユーザ情報検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class UserSearchServiceImpl implements UserSearchService {

    /** メールアドレスを検索条件に設定する際に使うAES暗号化処理 */
    private final Crypter crypter;
    /** ユーザ情報Mapper */
    private final UserMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param crypter
     *     メールアドレスを検索条件に設定する際に使うAES暗号化処理
     * @param mapper
     *     ユーザ情報Mapper
     */
    UserSearchServiceImpl(@Qualifier("aesCrypter") Crypter crypter, UserMapper mapper) {
        this.crypter = crypter;
        this.mapper = mapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<User> findById(Long seqUserId) {
        if (seqUserId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(mapper.findActiveById(seqUserId));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<User> findApiUsableById(Long seqUserId) {
        return Optional.ofNullable(mapper.findApiUsableById(seqUserId, DateTimeUtil.getSysDate().toLocalDate()));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<CompositeUser> findCompositUserById(Long seqUserId) {
        return Optional.ofNullable(mapper.findActiveDetail(seqUserId));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByMailAddress(String mailAddress) {
        return Optional.ofNullable(mapper.findActiveByMailAddress(crypter.encrypt(mailAddress)));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public boolean isExistByMailAddress(String mailAddress) {
        return mapper.countActiveByMailAddress(crypter.encrypt(mailAddress)) > 0;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeUser> findAll(SelectOption selectOption) {
        return mapper.findActiveDetails(selectOption);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeMonthlyRegData> findMonthly(LocalDateTime from,
            LocalDateTime to) {
        return mapper.selectUserByRegDate(from, to);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long countBySeqUserId(Long seqUserId) {
        return mapper.countActive(seqUserId);
    }

}
