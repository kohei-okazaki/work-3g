package jp.co.ha.business.db.crud;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.mapper.RootLoginInfoMapper;

/**
 * 管理者サイトユーザログイン情報検索サービス
 *
 * @version 1.0.0
 */
@Service
public class RootLoginInfoSearchService {

    /** 管理者サイトユーザログイン情報Mapper */
    private final RootLoginInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザログイン情報Mapper
     */
    RootLoginInfoSearchService(RootLoginInfoMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 指定した管理者サイトユーザログイン情報IDから管理者サイトユーザログイン情報を検索する
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 未削除の管理者ログイン情報。一致する情報がなければ空
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<RootLoginInfo> findById(Long seqLoginId) {

        if (seqLoginId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(mapper.findActiveById(seqLoginId));
    }

    /**
     * 管理サイトのログインIDから、権限を含むユーザ情報を取得する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 付与された権限ごとのユーザ情報
     */
    @Select
    @Transactional(readOnly = true)
    public List<CompositeRootUserInfo> findWithRolesById(Long seqLoginId) {
        return mapper.findActiveWithRoles(seqLoginId);
    }

}
