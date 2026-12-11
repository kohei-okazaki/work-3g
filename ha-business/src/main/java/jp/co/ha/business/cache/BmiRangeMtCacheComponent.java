package jp.co.ha.business.cache;

import java.util.List;
import java.util.function.Supplier;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import jp.co.ha.db.entity.BmiRangeMt;

/**
 * BMI区分の判定に使う有効なBMI範囲マスタの一覧をSpring Cacheで共有する。
 *
 * @version 1.0.0
 */
@Component
public class BmiRangeMtCacheComponent {

    /**
     * 一覧をキャッシュから取得し、未登録または期限切れの場合は検索処理を実行する。
     *
     * @param select
     *     有効なBMI範囲マスタを取得する検索処理
     * @return BMI範囲マスタの一覧
     */
    @Cacheable(cacheNames = "bmiRangeMt", key = "'all'", sync = true)
    public List<BmiRangeMt> get(Supplier<List<BmiRangeMt>> select) {
        return select.get();
    }

}
