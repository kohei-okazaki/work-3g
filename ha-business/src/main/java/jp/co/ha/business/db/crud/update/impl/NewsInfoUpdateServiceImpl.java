package jp.co.ha.business.db.crud.update.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.update.NewsInfoUpdateService;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.mapper.NewsInfoMapper;

/**
 * お知らせ情報更新サービス実装クラス
 * 
 * @version 1.0.0
 */
@Service
public class NewsInfoUpdateServiceImpl implements NewsInfoUpdateService {

    /** お知らせ情報Mapper */
    private final NewsInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     お知らせ情報Mapper
     */
    NewsInfoUpdateServiceImpl(NewsInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(NewsInfo entity) {
        if (entity == null || entity.getSeqNewsInfoId() == null) {
            throw new IllegalArgumentException("更新対象の主キーは必須です");
        }
        mapper.updateByPrimaryKeySelective(entity);
    }

}
