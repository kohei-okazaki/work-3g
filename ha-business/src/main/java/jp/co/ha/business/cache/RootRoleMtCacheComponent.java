package jp.co.ha.business.cache;

import org.springframework.stereotype.Component;

import jp.co.ha.common.db.BaseOnmemoryCache;
import jp.co.ha.db.entity.RootRoleMt;

/**
 * 管理者サイトの権限照会に使う権限マスタをメモリにキャッシュし、取得時に1時間の有効期限を確認する。
 *
 * @version 1.0.0
 */
@Component
public class RootRoleMtCacheComponent extends BaseOnmemoryCache<RootRoleMt> {

    @Override
    protected long getExpireSeconds() {
        return 1000 * 60 * 60;
    }

    @Override
    protected String getTableName() {
        return "ROOT_ROLE_MT";
    }

}
