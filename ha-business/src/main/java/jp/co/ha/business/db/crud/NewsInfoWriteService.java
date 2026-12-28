package jp.co.ha.business.db.crud;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Delete;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.mapper.NewsInfoMapper;

/**
 * お知らせの書き込みを担当する。
 *
 * @version 1.0.0
 */
@Service
public class NewsInfoWriteService {

    /** お知らせ情報Mapper */
    private final NewsInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     お知らせ情報Mapper
     */
    NewsInfoWriteService(NewsInfoMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * お知らせ情報を登録する
     *
     * @param entity
     *     お知らせ情報
     */
    @Insert
    @Transactional(rollbackFor = Exception.class)
    public void create(NewsInfo entity) {
        mapper.insert(entity);
    }

    /**
     * お知らせ情報を更新する
     *
     * @param entity
     *     お知らせ情報
     * @throws IllegalArgumentException
     *     更新対象の主キーが未指定の場合
     */
    @Update
    @Transactional(rollbackFor = Exception.class)
    public void update(NewsInfo entity) {
        if (entity == null || entity.getSeqNewsInfoId() == null) {
            throw new IllegalArgumentException("更新対象の主キーは必須です");
        }
        mapper.updateByPrimaryKeySelective(entity);
    }

    /**
     * 指定したお知らせ情報IDのお知らせ情報を削除する
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     */
    @Delete
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long seqNewsInfoId) {

        mapper.deleteByPrimaryKey(seqNewsInfoId);
    }
}
