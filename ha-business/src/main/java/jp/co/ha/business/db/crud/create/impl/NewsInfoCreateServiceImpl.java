package jp.co.ha.business.db.crud.create.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.create.NewsInfoCreateService;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.mapper.NewsInfoMapper;

/**
 * お知らせ情報登録サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class NewsInfoCreateServiceImpl implements NewsInfoCreateService {

    /** お知らせ情報Mapper */
    private final NewsInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     お知らせ情報Mapper
     */
    NewsInfoCreateServiceImpl(NewsInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(NewsInfo entity) {
        mapper.insert(entity);
    }

}
