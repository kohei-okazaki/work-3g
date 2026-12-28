package jp.co.ha.business.db.crud;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.mapper.RootUserNoteInfoMapper;

/**
 * 管理者サイトユーザメモ情報検索サービス
 *
 * @version 1.0.0
 */
@Service
public class RootUserNoteInfoSearchService {

    /** 管理者サイトユーザメモ情報Mapper */
    private final RootUserNoteInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザメモ情報Mapper
     */
    RootUserNoteInfoSearchService(RootUserNoteInfoMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 指定した管理者サイトユーザログイン情報IDの管理者サイトユーザメモ情報を検索する
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return 管理者サイトユーザメモ情報リスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<RootUserNoteInfo> findBySeqLoginId(Long seqLoginId,
            SelectOption selectOption) {
        return mapper.findActiveByLoginId(seqLoginId, selectOption);
    }

    /**
     * 指定したメモユーザ情報IDの管理者サイトユーザメモ情報を検索する
     *
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @return 管理者サイトユーザメモ情報
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<RootUserNoteInfo> findById(Long seqRootUserNoteInfoId) {

        if (seqRootUserNoteInfoId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(mapper.findActiveById(seqRootUserNoteInfoId));
    }

    /**
     * 指定された管理者サイトユーザログイン情報IDの管理者サイトユーザメモ情報の件数を返す<br>
     * ※NULLを指定した場合、管理者サイトユーザログイン情報IDを指定せず件数を取得
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 管理者サイトユーザメモ情報の件数
     */
    @Select
    @Transactional(readOnly = true)
    public long countBySeqLoginId(Long seqLoginId) {
        return mapper.countActive(seqLoginId);
    }

}
