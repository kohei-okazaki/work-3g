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
 * 分析連携の間は初回公開履歴で出力同士を直列化し、公開先の切替を妨げずに選択した版を読み切る。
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
     * 出力の排他を得てから現行版を一度だけ決める。対象日は出力先にだけ使う。
     *
     * @param targetDate
     *     分析の処理対象日
     * @return 履歴と照合済みの分析対象
     * @throws IllegalStateException
     *     公開実績がない場合、履歴またはマスタの件数が一致しない場合
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public FoodExport load(LocalDate targetDate) {
        if (foodImportHistoryMapper.lockFirstPublication() == null) {
            throw new IllegalStateException("公開に成功した取込がありません");
        }
        var version = foodVersionMapper.findReleased(null);
        if (version == null) {
            throw new IllegalStateException("公開中の版がありません");
        }
        Long id = version.versionId();
        var history = foodImportHistoryMapper.findResult(version.importId());
        if (history == null || !"PUBLISHED".equals(history.importStatus()) || !id.equals(history.versionId())) {
            throw new IllegalStateException("公開版と取込履歴が一致しません");
        }
        var categories = foodCategoryMtMapper.findByVersion(id);
        var foods = foodMtMapper.findByVersion(id);
        var nutrients = nutrientMtMapper.findByVersion(id).stream()
                .sorted(Comparator.comparing(NutrientMt::nutrientCode)).toList();
        var values = foodNutritionMtMapper.findByVersion(id);
        // 同一版内の外部キーと複合主キーにより、直積件数で全食品の全成分が揃ったことを確認できる。
        if (categories.isEmpty() || foods.isEmpty() || nutrients.isEmpty() || foods.size() != history.readCount()
                || values.size() != (long) foods.size() * nutrients.size()) {
            throw new IllegalStateException("公開時の食品数または食品別成分の件数が一致しません");
        }
        return new FoodExport(targetDate, version,
                new FoodChunk(categories, nutrients, foods, values));
    }
}
