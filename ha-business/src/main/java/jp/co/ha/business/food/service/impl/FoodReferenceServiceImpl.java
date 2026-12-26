package jp.co.ha.business.food.service.impl;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.food.dto.FoodDetail;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.FoodVersionMapper;

/**
 * 最初に公開済みの版IDを確定し、切替と重なっても同じ版の食品と成分を返す。
 *
 * @version 1.0.0
 */
@Service
@Transactional(readOnly = true)
public class FoodReferenceServiceImpl implements FoodReferenceService {

    /** 出典と公開先の確認 */
    private final FoodVersionMapper foodVersionMapper;
    /** 版内の食品 */
    private final FoodMtMapper foodMtMapper;
    /** 成分定義と基準値 */
    private final FoodNutritionMtMapper foodNutritionMtMapper;

    /**
     * 公開済みの版を照会する Mapper を受け取る。
     *
     * @param foodVersionMapper
     *     版の参照
     * @param foodMtMapper
     *     食品の参照
     * @param foodNutritionMtMapper
     *     成分の参照
     */
    FoodReferenceServiceImpl(FoodVersionMapper foodVersionMapper, FoodMtMapper foodMtMapper,
            FoodNutritionMtMapper foodNutritionMtMapper) {
        this.foodVersionMapper = foodVersionMapper;
        this.foodMtMapper = foodMtMapper;
        this.foodNutritionMtMapper = foodNutritionMtMapper;
    }

    @Override
    public Optional<FoodDetail> findCurrent(String foodNo) {
        return find(null, foodNo);
    }

    @Override
    public Optional<FoodDetail> findAtVersion(long versionId, String foodNo) {
        return find(versionId, foodNo);
    }

    /**
     * 指定版がない場合だけ公開先から版を決定する。
     *
     * @param versionId
     *     版ID。通常検索は未指定
     * @param foodNo
     *     食品番号
     * @return 版・食品が見つからない場合は空
     */
    private Optional<FoodDetail> find(Long versionId, String foodNo) {
        return Optional.ofNullable(foodVersionMapper.findReleased(versionId))
                .flatMap(version -> Optional.ofNullable(foodMtMapper.findReleased(version.versionId(), foodNo))
                        .map(food -> new FoodDetail(version, food,
                                foodNutritionMtMapper.findReleased(version.versionId(), foodNo))));
    }
}
