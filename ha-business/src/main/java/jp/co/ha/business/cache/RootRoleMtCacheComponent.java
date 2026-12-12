package jp.co.ha.business.cache;

import java.util.List;
import java.util.function.Supplier;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import jp.co.ha.db.entity.RootRoleMt;

/**
 * 管理者サイトの権限照会に使う有効な権限マスタの一覧をSpring Cacheで共有する。
 *
 * @version 1.0.0
 */
@Component
public class RootRoleMtCacheComponent {

    /**
     * 一覧をキャッシュから取得し、未登録または期限切れの場合は検索処理を実行する。
     *
     * @param select
     *     有効な権限マスタを取得する検索処理
     * @return 権限マスタの一覧
     */
    @Cacheable(cacheNames = "rootRoleMt", key = "'all'", sync = true)
    public List<RootRoleMt> get(Supplier<List<RootRoleMt>> select) {
        return select.get();
    }

}
