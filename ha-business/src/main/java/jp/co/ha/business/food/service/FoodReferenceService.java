package jp.co.ha.business.food.service;

import static jp.co.ha.business.food.FoodSelectionException.Reason.FOOD_CHANGED;
import static jp.co.ha.business.food.FoodSelectionException.Reason.INVALID;
import static jp.co.ha.business.food.FoodSelectionException.Reason.NO_MASTER;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.FoodCatalog.Definitions;
import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.FoodCatalog.Item;
import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;
import jp.co.ha.business.food.dto.FoodCatalog.Page;
import jp.co.ha.business.food.dto.FoodCatalog.Serving;
import jp.co.ha.business.food.dto.FoodCatalog;
import jp.co.ha.db.dto.FoodCitation;
import jp.co.ha.db.dto.FoodNutrient;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 新規選択で使う現在のマスタを照会する。<br>
 * 一貫性読み取りで食品と成分を同じ時点から取得する。
 *
 * @version 1.0.0
 */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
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
    /** マスタの食品 */
    private final FoodMtMapper foodMtMapper;
    /** 成分定義と基準値 */
    private final FoodNutritionMtMapper foodNutritionMtMapper;

    /**
     * 食品マスタを照会する Mapper を受け取る。
     *
     * @param foodMtMapper
     *     食品の参照
     * @param foodNutritionMtMapper
     *     成分の参照
     * @param foodCategoryMtMapper
     *     食品群の参照
     * @param nutrientMtMapper
     *     成分定義の参照
     */
    FoodReferenceService(FoodMtMapper foodMtMapper,
            FoodNutritionMtMapper foodNutritionMtMapper, FoodCategoryMtMapper foodCategoryMtMapper,
            NutrientMtMapper nutrientMtMapper) {
        this.foodCategoryMtMapper = foodCategoryMtMapper;
        this.nutrientMtMapper = nutrientMtMapper;
        this.foodMtMapper = foodMtMapper;
        this.foodNutritionMtMapper = foodNutritionMtMapper;
    }

    /**
     * 現在のマスタで食品を照会する。
     *
     * @param foodNo
     *     食品番号
     * @return 未登録・未収録なら空
     */
    public Optional<Serving> findCurrent(String foodNo) {
        var source = foodCategoryMtMapper.findSource();
        return source == null ? Optional.empty() : servingAt(source, foodNo, BigDecimal.valueOf(100));
    }

    /**
     * 現在のマスタと分類をまとめて取得する。
     *
     * @return 食品分類の選択肢
     */
    public FoodCatalog catalog() {
        return catalog(current());
    }

    /**
     * マスタの栄養素の名称・単位・精度を取得する。
     *
     * @return 成分定義
     */
    public Definitions definitions() {
        return new Definitions(current(), nutrientMtMapper.findAll());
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
     * @return 出典、分類、食品と主成分、後続の有無
     * @throws FoodSelectionException
     *     条件不正、マスタ未登録の場合
     */
    public Page search(String name, String category, int page) {
        if (page < 0) {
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
        var catalog = catalog();
        var groups = groups(catalog);
        if (category != null && !groups.containsKey(category)) {
            throw new FoodSelectionException(INVALID);
        }
        var rows = foodMtMapper.search(term, category, (long) page * PAGE_SIZE, PAGE_SIZE + 1);
        if (rows.isEmpty()) {
            return new Page(catalog, List.of(), page, false);
        }
        var foods = rows.stream().limit(PAGE_SIZE).toList();
        var numbers = foods.stream().map(FoodMt::foodNo).toList();
        var values = foodNutritionMtMapper.findSummary(numbers, SUMMARY_CODES).stream()
                .collect(Collectors.groupingBy(FoodNutrient::foodNo));
        var items = foods.stream().map(row -> new Item(food(row, groups, null),
                values.getOrDefault(row.foodNo(), List.of()).stream()
                        .map(value -> nutrient(value, row.baseWeightG(), row.baseWeightG())).toList())).toList();
        return new Page(catalog, items, page, rows.size() > PAGE_SIZE);
    }

    /**
     * 可食部の指定重量で全成分を換算する。
     *
     * @param foodNo
     *     5桁の食品番号
     * @param weightG
     *     可食部の重量（g）
     * @return 同じ表示順の基準値と未丸めの換算値
     * @throws FoodSelectionException
     *     重量・選択が不正、マスタ未登録の場合
     */
    public Serving serving(String foodNo, BigDecimal weightG) {
        if (foodNo == null || !foodNo.matches("[0-9]{5}") || !validWeight(weightG)) {
            throw new FoodSelectionException(INVALID);
        }
        return servingAt(current(), foodNo, weightG).orElseThrow(() -> new FoodSelectionException(INVALID));
    }

    /**
     * 新規選択した食品を再取得し、内容の変更や廃止を検出する。
     *
     * @param foodNo
     *     食品番号
     * @param selectionHash
     *     選択時の照合値
     * @param weightG
     *     可食部重量
     * @return 確認した食品の換算結果
     * @throws FoodSelectionException
     *     再確認が必要な場合
     */
    public Serving selected(String foodNo, String selectionHash, BigDecimal weightG) {
        if (foodNo == null || !foodNo.matches("[0-9]{5}") || !validWeight(weightG)) {
            throw new FoodSelectionException(INVALID);
        }
        return servingAt(current(), foodNo, weightG)
                .filter(item -> item.food().selectionHash().equals(selectionHash))
                .orElseThrow(() -> new FoodSelectionException(FOOD_CHANGED));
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
     * 現在の食品を指定重量で換算する。
     *
     * @param source
     *     出典
     * @param foodNo
     *     食品番号
     * @param weightG
     *     検証済みの可食部重量
     * @return マスタに存在しない場合は空
     */
    Optional<Serving> servingAt(FoodCitation source, String foodNo, BigDecimal weightG) {
        var row = foodMtMapper.findByFoodNo(foodNo);
        if (row == null) {
            return Optional.empty();
        }
        var values = foodNutritionMtMapper.findByFoodNo(foodNo);
        var base = row.baseWeightG();
        var groups = groups(catalog(source));
        String hash = selectionHash(source, row, groups.get(row.categoryCode()), values);
        return Optional.of(new Serving(source, food(row, groups, hash), row.refuseRate(), row.remarks(), weightG,
                values.stream().map(value -> nutrient(value, base, base)).toList(),
                values.stream().map(value -> nutrient(value, weightG, base)).toList()));
    }

    /**
     * マスタと同じトランザクションで出典を取得する。
     *
     * @return 出典
     * @throws FoodSelectionException
     *     未取込の場合
     */
    FoodCitation current() {
        var source = foodCategoryMtMapper.findSource();
        if (source == null) {
            throw new FoodSelectionException(NO_MASTER);
        }
        return source;
    }

    /**
     * 出典と食品群をまとめる。
     *
     * @param source
     *     出典
     * @return 出典と分類
     */
    private FoodCatalog catalog(FoodCitation source) {
        return new FoodCatalog(source, foodCategoryMtMapper.findAll());
    }

    /**
     * マスタの食品群コードと名称を対応付ける。
     *
     * @param catalog
     *     出典と分類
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
     * @param selectionHash
     *     詳細確認時の照合値。検索一覧では null
     */
    private Food food(FoodMt row, Map<String, String> groups, String selectionHash) {
        return new Food(row.foodNo(), row.foodName(), row.categoryCode(), groups.get(row.categoryCode()),
                row.cookingState(), row.baseWeightG(), selectionHash);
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
        return new Nutrient(row.nutrientCode(), row.nutrientName(), row.unit(), row.displayScale(),
                row.amount(), row.valueStatus(), row.noteMark(), row.energyUsed(), row.amount(),
                row.rawValue(), row.displayOrder()).atWeight(weight, base);
    }

    /**
     * 番号単位で、表示情報・基準値と出典から照合値を作る。同じ原本の再取込では変わらない。
     *
     * @param source
     *     出典
     * @param row
     *     食品
     * @param category
     *     食品群名
     * @param values
     *     表示順の全成分
     * @return 内容の SHA-256
     * @throws IllegalStateException
     *     実行環境で SHA-256 を利用できない場合
     */
    private String selectionHash(FoodCitation source, FoodMt row, String category, List<FoodNutrient> values) {
        var data = new StringBuilder();
        append(data, source.edition(), source.updatedOn(), source.correctionDate(), source.correctionNo(),
                source.citation(), source.sourceUrl(), row.foodNo(), row.foodName(), row.categoryCode(), category,
                row.cookingState(), row.baseWeightG(), row.refuseRate(), row.remarks());
        for (var value : values) {
            append(data, value.nutrientCode(), value.nutrientName(), value.unit(), value.displayScale(),
                    value.displayOrder(), value.amount(), value.rawValue(), value.valueStatus(),
                    value.noteMark(), value.energyUsed());
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(data.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * 空文字・未記載や文字列の境界を区別する。
     *
     * @param data
     *     連結先
     * @param fields
     *     順序を固定した照合項目
     */
    private void append(StringBuilder data, Object... fields) {
        for (Object field : fields) {
            String value = field == null ? "" : field.toString();
            data.append(field == null ? -1 : value.length()).append(':').append(value);
        }
    }
}
