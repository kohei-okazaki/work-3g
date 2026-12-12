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
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.entity.UserExample;
import jp.co.ha.db.entity.UserKey;
import jp.co.ha.db.entity.custom.CompositeMonthlyRegData;
import jp.co.ha.db.entity.custom.CompositeUser;
import jp.co.ha.db.mapper.UserMapper;
import jp.co.ha.db.mapper.custom.CompositeMonthlyMapper;
import jp.co.ha.db.mapper.custom.CompositeUserMapper;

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
    /** ユーザ関連テーブル情報の複合Mapper */
    private final CompositeUserMapper compositeUserMapper;
    /** 月ごとの健康情報Mapper */
    private final CompositeMonthlyMapper compositeMonthlyMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param crypter
     *     メールアドレスを検索条件に設定する際に使うAES暗号化処理
     * @param mapper
     *     ユーザ情報Mapper
     * @param compositeUserMapper
     *     ユーザ関連テーブル情報の複合Mapper
     * @param compositeMonthlyMapper
     *     月ごとの健康情報Mapper
     */
    UserSearchServiceImpl(@Qualifier("aesCrypter") Crypter crypter, UserMapper mapper,
            CompositeUserMapper compositeUserMapper,
            CompositeMonthlyMapper compositeMonthlyMapper) {
        this.crypter = crypter;
        this.mapper = mapper;
        this.compositeUserMapper = compositeUserMapper;
        this.compositeMonthlyMapper = compositeMonthlyMapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<User> findById(Long seqUserId) {
        if (seqUserId == null) {
            return Optional.empty();
        }
        UserExample example = new UserExample();
        example.createCriteria()
                .andSeqUserIdEqualTo(seqUserId)
                .andDeleteFlagEqualTo(false);
        return mapper.selectByExample(example).stream().findFirst();
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<User> findApiUsableById(Long seqUserId) {

        UserExample example = new UserExample();
        UserExample.Criteria criteria = example.createCriteria();
        criteria.andSeqUserIdEqualTo(seqUserId);
        criteria.andDeleteFlagEqualTo(false);
        criteria.andPasswordExpireGreaterThanOrEqualTo(
                DateTimeUtil.getSysDate().toLocalDate());

        List<User> list = mapper.selectByExample(example);
        return Optional.ofNullable(CollectionUtil.isEmpty(list) ? null : list.getFirst());
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<CompositeUser> findCompositUserById(Long seqUserId) {
        UserKey key = new UserKey();
        key.setSeqUserId(seqUserId);
        return Optional.ofNullable(compositeUserMapper.selectByPrimaryKey(key));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByMailAddress(String mailAddress) {

        UserExample example = new UserExample();
        UserExample.Criteria criteria = example.createCriteria();

        // メールアドレス
        criteria.andMailAddressEqualTo(crypter.encrypt(mailAddress));
        // 削除フラグ
        criteria.andDeleteFlagEqualTo(false);

        List<User> list = mapper.selectByExample(example);

        // ユーザ情報.メールアドレスは複数レコード存在する想定はないため、先頭1件を使用
        return Optional.ofNullable(CollectionUtil.isEmpty(list) ? null : list.getFirst());
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public boolean isExistByMailAddress(String mailAddress) {

        UserExample example = new UserExample();
        UserExample.Criteria criteria = example.createCriteria();

        // メールアドレス
        criteria.andMailAddressEqualTo(crypter.encrypt(mailAddress));
        // 削除フラグ
        criteria.andDeleteFlagEqualTo(false);

        long count = mapper.countByExample(example);
        return count > 0;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeUser> findAll(SelectOption selectOption) {

        UserExample example = new UserExample();
        example.setOrderByClause(selectOption.getOrderBy());
        example.setPageable(selectOption.getPageable());

        return compositeUserMapper.selectAll(example);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeMonthlyRegData> findMonthly(LocalDateTime from,
            LocalDateTime to) {
        return compositeMonthlyMapper.selectUserByRegDate(from, to);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long countBySeqUserId(Long seqUserId) {

        UserExample example = new UserExample();
        UserExample.Criteria criteria = example.createCriteria();
        if (seqUserId != null) {
            // ユーザID
            criteria.andSeqUserIdEqualTo(seqUserId);
        }
        criteria.andDeleteFlagEqualTo(false);
        return mapper.countByExample(example);
    }

}
