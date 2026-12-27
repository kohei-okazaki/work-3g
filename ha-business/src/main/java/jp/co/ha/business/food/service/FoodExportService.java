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
import jp.co.ha.db.mapper.FoodVersionMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 分析連携の間は同じ配置日の代表となる履歴行をロックし、公開先の切替を妨げず旧版も抽出する。
 *
 * @version 1.0.0
 */
@Service
public class FoodExportService {

    /** 出力の排他と成功判定 */
    private final FoodImportHistoryMapper foodImportHistoryMapper;
    /** 公開済みの版と出典 */
    private final FoodVersionMapper foodVersionMapper;
    /** 食品分類 */
    private final FoodCategoryMtMapper foodCategoryMtMapper;
    /** 食品 */
    private final FoodMtMapper foodMtMapper;
    /** 成分定義 */
    private final NutrientMtMapper nutrientMtMapper;
    /** 食品別成分 */
    private final FoodNutritionMtMapper foodNutritionMtMapper;

    /**
     * 取込と版を照合し、関連するマスタを取得するための Mapper を受け取る。
     *
     * @param foodImportHistoryMapper
     *     取込履歴
     * @param foodVersionMapper
     *     成分表の版
     * @param foodCategoryMtMapper
     *     食品分類
     * @param foodMtMapper
     *     食品
     * @param nutrientMtMapper
     *     成分定義
     * @param foodNutritionMtMapper
     *     食品別成分
     */
    FoodExportService(FoodImportHistoryMapper foodImportHistoryMapper, FoodVersionMapper foodVersionMapper,
            FoodCategoryMtMapper foodCategoryMtMapper, FoodMtMapper foodMtMapper, NutrientMtMapper nutrientMtMapper,
            FoodNutritionMtMapper foodNutritionMtMapper) {
        this.foodImportHistoryMapper = foodImportHistoryMapper;
        this.foodVersionMapper = foodVersionMapper;
        this.foodCategoryMtMapper = foodCategoryMtMapper;
        this.foodMtMapper = foodMtMapper;
        this.nutrientMtMapper = nutrientMtMapper;
        this.foodNutritionMtMapper = foodNutritionMtMapper;
    }

    /**
     * 呼出元の取引が終わるまで同じ配置日の別の出力を待たせる。
     *
     * @param importId
     *     元の取込ID
     * @param publishedVersionId
     *     引き渡された版ID。再送時は未指定
     * @param targetDate
     *     引き渡された配置日。再送時は未指定
     * @return 履歴と照合済みの分析対象
     * @throws IllegalStateException
     *     公開実績がない場合、引数またはマスタの件数が一致しない場合
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public FoodExport load(long importId, Long publishedVersionId, LocalDate targetDate) {
        if (foodImportHistoryMapper.lockExportDate(importId) == null) {
            throw new IllegalStateException("公開に成功した取込がありません");
        }
        var history = foodImportHistoryMapper.findResult(importId);
        Long id = history.versionId();
        if (id == null || (publishedVersionId == null) != (targetDate == null)
                || publishedVersionId != null && (!id.equals(publishedVersionId) || !history.targetDate().equals(targetDate))) {
            throw new IllegalStateException("取込履歴と出力指定が一致しません");
        }
        var version = foodVersionMapper.findReleased(id);
        if (version == null || version.importId() != importId) {
            throw new IllegalStateException("公開済みの版を特定できません");
        }
        var categories = foodCategoryMtMapper.findByVersion(id);
        var foods = foodMtMapper.findByVersion(id);
        var nutrients = nutrientMtMapper.findByVersion(id).stream()
                .sorted(Comparator.comparing(NutrientMt::nutrientCode)).toList();
        var values = foodNutritionMtMapper.findByVersion(id);
        // 同一版内の外部キーと複合主キーにより、直積件数で全食品の全成分が揃ったことを確認できる。
        if (categories.isEmpty() || nutrients.isEmpty() || foods.size() != history.readCount()
                || values.size() != (long) foods.size() * nutrients.size()) {
            throw new IllegalStateException("公開時の食品数または食品別成分の件数が一致しません");
        }
        return new FoodExport(history.targetDate(), history.sha256(), version,
                new FoodChunk(categories, nutrients, foods, values));
    }
}
