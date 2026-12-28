package jp.co.ha.business.db.crud;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.mapper.NewsInfoMapper;

/**
 * お知らせ情報検索サービス
 *
 * @version 1.0.0
 */
@Service
public class NewsInfoSearchService {

    /** お知らせ情報Mapper */
    private final NewsInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     お知らせ情報Mapper
     */
    NewsInfoSearchService(NewsInfoMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * お知らせ情報を検索する
     *
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return お知らせ情報
     */
    @Select
    @Transactional(readOnly = true)
    public List<NewsInfo> findAll(SelectOption selectOption) {
        return mapper.findActive(selectOption);
    }

    /**
     * 指定されたお知らせ情報IDのお知らせ情報を件数を返す
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return お知らせ情報を件数
     */
    @Select
    @Transactional(readOnly = true)
    public long countBySeqNewsInfoId(Long seqNewsInfoId) {
        return mapper.countActive(seqNewsInfoId);
    }

    /**
     * 指定したお知らせ情報IDのお知らせ情報を検索する
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return お知らせ情報
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<NewsInfo> findById(Long seqNewsInfoId) {
        if (seqNewsInfoId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(mapper.findActiveById(seqNewsInfoId));
    }

}
