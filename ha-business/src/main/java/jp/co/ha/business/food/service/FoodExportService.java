package jp.co.ha.business.food.service;

import java.time.LocalDate;
import java.util.Comparator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.food.dto.FoodChunk;
import jp.co.ha.business.food.dto.FoodExport;
import jp.co.ha.db.entity.NutrientMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodImportHistoryMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 分析連携の間は先頭の履歴行で出力同士を直列化し、同一の DB スナップショットから4表を取得する。
 *
 * @version 1.0.0
 */
@Service
public class FoodExportService {

    /** 出力の排他と成功判定 */
    private final FoodImportHistoryMapper foodImportHistoryMapper;
    /** 食品分類 */
    private final FoodCategoryMtMapper foodCategoryMtMapper;
    /** 食品 */
    private final FoodMtMapper foodMtMapper;
    /** 成分定義 */
    private final NutrientMtMapper nutrientMtMapper;
    /** 食品別成分 */
    private final FoodNutritionMtMapper foodNutritionMtMapper;

    /**
     * 関連するマスタを取得するための Mapper を受け取る。
     *
     * @param foodImportHistoryMapper
     *     取込履歴
     * @param foodCategoryMtMapper
     *     食品分類
     * @param foodMtMapper
     *     食品
     * @param nutrientMtMapper
     *     成分定義
     * @param foodNutritionMtMapper
     *     食品別成分
     */
    FoodExportService(FoodImportHistoryMapper foodImportHistoryMapper,
            FoodCategoryMtMapper foodCategoryMtMapper, FoodMtMapper foodMtMapper, NutrientMtMapper nutrientMtMapper,
            FoodNutritionMtMapper foodNutritionMtMapper) {
        this.foodImportHistoryMapper = foodImportHistoryMapper;
        this.foodCategoryMtMapper = foodCategoryMtMapper;
        this.foodMtMapper = foodMtMapper;
        this.nutrientMtMapper = nutrientMtMapper;
        this.foodNutritionMtMapper = foodNutritionMtMapper;
    }

    /**
     * 出力の排他を得てから同じトランザクションで全件を読む。対象日は出力先にだけ使う。
     *
     * @param targetDate
     *     分析の処理対象日
     * @return 履歴と照合済みの分析対象
     * @throws IllegalStateException
     *     未登録の場合、またはマスタの件数が一致しない場合
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public FoodExport load(LocalDate targetDate) {
        foodImportHistoryMapper.lockForExport();
        var categories = foodCategoryMtMapper.findAll();
        var foods = foodMtMapper.findAll();
        var nutrients = nutrientMtMapper.findAll().stream()
                .sorted(Comparator.comparing(NutrientMt::nutrientCode)).toList();
        var values = foodNutritionMtMapper.findAll();
        // 外部キーと複合主キーにより、直積件数で全食品の全成分が揃ったことを確認できる。
        if (categories.isEmpty() || foods.isEmpty() || nutrients.isEmpty()
                || values.size() != (long) foods.size() * nutrients.size()) {
            throw new IllegalStateException("食品マスタが未登録または不完全です");
        }
        return new FoodExport(targetDate, new FoodChunk(categories, nutrients, foods, values));
    }
}
