package jp.co.ha.business.cache;

import org.springframework.stereotype.Component;

import jp.co.ha.common.db.BaseOnmemoryCache;
import jp.co.ha.db.entity.BmiRangeMt;

/**
 * BMI区分の判定に使うBMI範囲マスタをメモリにキャッシュし、取得時に1時間の有効期限を確認する。
 *
 * @version 1.0.0
 */
@Component
public class BmiRangeMtCacheComponent extends BaseOnmemoryCache<BmiRangeMt> {

    @Override
    protected long getExpireSeconds() {
        return 1000 * 60 * 60;
    }

    @Override
    protected String getTableName() {
        return "BMI_RANGE_MT";
    }

}
