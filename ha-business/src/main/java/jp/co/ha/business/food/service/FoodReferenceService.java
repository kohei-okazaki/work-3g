package jp.co.ha.business.food.service;

import static jp.co.ha.business.food.FoodSelectionException.Reason.INVALID;
import static jp.co.ha.business.food.FoodSelectionException.Reason.NOT_PUBLISHED;
import static jp.co.ha.business.food.FoodSelectionException.Reason.VERSION_CHANGED;

import java.math.BigDecimal;
import java.math.MathContext;
import java.text.Normalizer;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.FoodCatalog;
import jp.co.ha.business.food.dto.FoodCatalog.Definitions;
import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.FoodCatalog.Item;
import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;
import jp.co.ha.business.food.dto.FoodCatalog.Page;
import jp.co.ha.business.food.dto.FoodCatalog.Serving;
import jp.co.ha.business.food.dto.FoodDetail;
import jp.co.ha.db.dto.FoodNutrient;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.FoodVersionMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 新規選択で使う現在の公開版と、履歴に保存した版の照会を区別する。<br>
 * 最初に公開済みの版IDを確定し、切替と重なっても同じ版の食品と成分を返す。
 *
 * @version 1.0.0
 */
@Service
@Transactional(readOnly = true)
public class FoodReferenceService {

    /** 食品単位の表示件数 */
    private static final int PAGE_SIZE = 20;
    /** エネルギー、たんぱく質、脂質、炭水化物、食物繊維、食塩相当量 */
    private static final List<String> SUMMARY_CODES = List.of(
            "ENERC_KCAL", "PROT-", "FAT-", "CHOCDF-", "FIB-", "NACL_EQ");

    /** 食品群の照会 */
    private final FoodCategoryMtMapper foodCategoryMtMapper;
    /** 成分定義の照会 */
    private final NutrientMtMapper nutrientMtMapper;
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
     * @param foodCategoryMtMapper
     *     食品群の参照
     * @param nutrientMtMapper
     *     成分定義の参照
     */
    FoodReferenceService(FoodVersionMapper foodVersionMapper, FoodMtMapper foodMtMapper,
            FoodNutritionMtMapper foodNutritionMtMapper, FoodCategoryMtMapper foodCategoryMtMapper,
            NutrientMtMapper nutrientMtMapper) {
        this.foodCategoryMtMapper = foodCategoryMtMapper;
        this.nutrientMtMapper = nutrientMtMapper;
        this.foodVersionMapper = foodVersionMapper;
        this.foodMtMapper = foodMtMapper;
        this.foodNutritionMtMapper = foodNutritionMtMapper;
    }

    /**
     * 現在の公開版で食品を照会する。
     *
     * @param foodNo
     *     食品番号
     * @return 未公開・未収録なら空
     */
    public Optional<FoodDetail> findCurrent(String foodNo) {
        return find(null, foodNo);
    }

    /**
     * 以前の公開版を含め、指定した成功版に固定して照会する。
     *
     * @param versionId
     *     保存版ID
     * @param foodNo
     *     食品番号
     * @return 公開実績なし・未収録なら空
     */
    public Optional<FoodDetail> findAtVersion(long versionId, String foodNo) {
        return find(versionId, foodNo);
    }

    /**
     * 現在の公開版と分類をまとめて取得する。
     *
     * @return 食品分類の選択肢
     */
    public FoodCatalog catalog() {
        return catalog(current(null));
    }

    /**
     * 公開版の栄養素の名称・単位・精度を取得する。
     *
     * @param versionId
     *     確認する版。省略時は現在の公開版
     * @return 成分定義
     */
    public Definitions definitions(Long versionId) {
        var version = current(versionId);
        return new Definitions(version, nutrientMtMapper.findByVersion(version.versionId()));
    }

    /**
     * 取込時と同じ形式に正規化し、食品単位で切り出した後に主成分を一括取得する。
     *
     * @param name
     *     食品名。条件なしならnull
     * @param category
     *     食品群コード。条件なしならnull
     * @param page
     *     0始まりのページ番号
     * @param versionId
     *     検索開始時の公開版。先頭ページだけ省略可
     * @return 版、分類、食品と主成分、後続の有無
     * @throws FoodSelectionException
     *     条件不正、未公開または版変更の場合
     */
    public Page search(String name, String category, int page, Long versionId) {
        if (page < 0 || (page > 0 && versionId == null)) {
            throw new FoodSelectionException(INVALID);
        }
        String term = null;
        if (name != null) {
            String stripped = name.strip();
            term = Normalizer.normalize(stripped, Normalizer.Form.NFKC).strip().replaceAll("(?U)\\s+", " ");
            if (term.isBlank() || stripped.codePointCount(0, stripped.length()) > 100) {
                throw new FoodSelectionException(INVALID);
            }
        }
        var catalog = catalog(current(versionId));
        var groups = groups(catalog);
        if (category != null && !groups.containsKey(category)) {
            throw new FoodSelectionException(INVALID);
        }
        long id = catalog.version().versionId();
        var rows = foodMtMapper.search(id, term, category, (long) page * PAGE_SIZE, PAGE_SIZE + 1);
        if (rows.isEmpty()) {
            return new Page(catalog, List.of(), page, false);
        }
        var foods = rows.stream().limit(PAGE_SIZE).toList();
        var numbers = foods.stream().map(FoodMt::foodNo).toList();
        var values = foodNutritionMtMapper.findSummary(id, numbers, SUMMARY_CODES).stream()
                .collect(Collectors.groupingBy(FoodNutrient::foodNo));
        var items = foods.stream().map(row -> new Item(food(row, groups),
                values.getOrDefault(row.foodNo(), List.of()).stream()
                        .map(value -> nutrient(value, row.baseWeightG(), row.baseWeightG())).toList())).toList();
        return new Page(catalog, items, page, rows.size() > PAGE_SIZE);
    }

    /**
     * 版の変更や廃止を検出し、可食部の指定重量で全成分を換算する。
     *
     * @param foodNo
     *     5桁の食品番号
     * @param versionId
     *     選択した版
     * @param weightG
     *     可食部の重量（g）
     * @return 同じ版・表示順の基準値と未丸めの換算値
     * @throws FoodSelectionException
     *     重量・選択が不正、未公開または版変更の場合
     */
    public Serving serving(String foodNo, Long versionId, BigDecimal weightG) {
        if (foodNo == null || !foodNo.matches("[0-9]{5}") || versionId == null
                || !validWeight(weightG)) {
            throw new FoodSelectionException(INVALID);
        }
        return servingAt(current(versionId), foodNo, weightG).orElseThrow(() -> new FoodSelectionException(INVALID));
    }

    /**
     * 可食部の摂取量として指定できる範囲と小数桁を判定する。
     *
     * @param weightG
     *     可食部の重量（g）
     * @return 指定できる場合はtrue
     */
    public static boolean validWeight(BigDecimal weightG) {
        return weightG != null && weightG.scale() <= 1 && weightG.signum() > 0
                && weightG.compareTo(new BigDecimal("9999.9")) <= 0;
    }

    /**
     * 食事の所属と参照版を確定した後、その版の食品を同じ規則で換算する。
     *
     * @param version
     *     公開版または履歴の保存版
     * @param foodNo
     *     食品番号
     * @param weightG
     *     検証済みの可食部重量
     * @return 指定版に存在しない場合は空
     */
    Optional<Serving> servingAt(FoodVersionInfo version, String foodNo, BigDecimal weightG) {
        var row = foodMtMapper.findReleased(version.versionId(), foodNo);
        if (row == null) {
            return Optional.empty();
        }
        var values = foodNutritionMtMapper.findReleased(version.versionId(), foodNo);
        var base = row.baseWeightG();
        return Optional.of(new Serving(version, food(row, groups(catalog(version))), row.refuseRate(), row.remarks(), weightG,
                values.stream().map(value -> nutrient(value, base, base)).toList(),
                values.stream().map(value -> nutrient(value, weightG, base)).toList()));
    }

    /**
     * 新規選択では古い公開実績にフォールバックしない。
     *
     * @param expected
     *     選択時の版。初回はnull
     * @return 現在の公開版
     * @throws FoodSelectionException
     *     版が不正、未公開または切替済みの場合
     */
    FoodVersionInfo current(Long expected) {
        if (expected != null && expected <= 0) {
            throw new FoodSelectionException(INVALID);
        }
        var version = foodVersionMapper.findReleased(null);
        if (version == null) {
            throw new FoodSelectionException(NOT_PUBLISHED);
        }
        if (expected != null && !expected.equals(version.versionId())) {
            throw new FoodSelectionException(VERSION_CHANGED);
        }
        return version;
    }

    /**
     * 呼び出しの途中で公開先が変わっても確定済みの版を使う。
     *
     * @param version
     *     対象版
     * @return 版と分類
     */
    private FoodCatalog catalog(FoodVersionInfo version) {
        return new FoodCatalog(version, foodCategoryMtMapper.findByVersion(version.versionId()));
    }

    /**
     * 公開版の食品群コードと名称を対応付ける。
     *
     * @param catalog
     *     版と分類
     * @return 食品群コード別の名称
     */
    private Map<String, String> groups(FoodCatalog catalog) {
        return catalog.categories().stream()
                .collect(Collectors.toMap(FoodCategoryMt::categoryCode, FoodCategoryMt::categoryName));
    }

    /**
     * 食品を選択するための情報をまとめる。
     *
     * @param row
     *     調理状態別の食品
     * @param groups
     *     食品群コード別の名称
     * @return 分類名を含む食品
     */
    private Food food(FoodMt row, Map<String, String> groups) {
        return new Food(row.foodNo(), row.foodName(), row.categoryCode(), groups.get(row.categoryCode()),
                row.cookingState(), row.baseWeightG(), row.versionId());
    }

    /**
     * 数値を持つ成分だけを換算し、推定・微量等の区分と付記を引き継ぐ。
     *
     * @param row
     *     原表の成分
     * @param weight
     *     可食部の重量
     * @param base
     *     基準重量
     * @return 未丸めの値と単位・状態
     */
    private Nutrient nutrient(FoodNutrient row, BigDecimal weight, BigDecimal base) {
        BigDecimal amount = row.amount();
        if (amount != null && weight.compareTo(base) != 0) {
            // 可食部100 gでは有限小数のまま保持し、異なる基準重量で循環する場合に限り精度を制限する。
            amount = amount.multiply(weight).divide(base, MathContext.DECIMAL128);
        }
        return new Nutrient(row.nutrientCode(), row.nutrientName(), row.unit(), row.displayScale(),
                amount, row.valueStatus(), row.noteMark(), row.energyUsed());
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
