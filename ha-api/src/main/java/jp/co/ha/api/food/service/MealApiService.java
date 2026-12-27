package jp.co.ha.api.food.service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.MealRecord;
import jp.co.ha.business.food.dto.MealRecord.Candidate;
import jp.co.ha.business.food.dto.MealRecord.Favorite;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Selection;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.common.exception.BaseException;

/**
 * 栄養操作の認可後に食事の要求を検証し、公開する項目だけを応答に含める。
 *
 * @version 1.0.0
 */
@Service
public class MealApiService {

    /** 削除と解除の正常応答 */
    private static final String DELETED = "{\"result\":\"0\"}";
    /** 栄養操作の共通入出力 */
    private final FoodApiService foodApiService;
    /** 食事の共通処理 */
    private final MealService mealService;

    /**
     * 栄養操作の認可と食事管理を受け取る。
     *
     * @param foodApiService
     *     食品APIと共通の入出力
     * @param mealService
     *     本人の食事と食品を扱う共通業務
     */
    MealApiService(FoodApiService foodApiService, MealService mealService) {
        this.foodApiService = foodApiService;
        this.mealService = mealService;
    }

    /**
     * 食事履歴一覧取得の認可と入出力を処理する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    public String history(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            byte[] body) throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of("from", "to", "meal_type", "page"));
        require(body == null);
        var result = mealService.history(seqUserId, foodApiService.date(query.getFirst("from")),
                foodApiService.date(query.getFirst("to")),
                query.getFirst("meal_type"), page(query));
        return foodApiService.success(Map.of("items", result.items().stream().map(item -> meal(item, false)).toList(),
                "page", result.page(), "has_next", result.hasNext()));
    }

    /**
     * 食事登録の認可と入出力を処理する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    public String create(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            String contentType, byte[] body) throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of());
        var fields = fields(foodApiService.read(contentType, body, Object.class), "date", "meal_type", "memo", "items");
        return foodApiService.success(mealService.create(seqUserId, input(fields, false)));
    }

    /**
     * 食事詳細取得の認可と入出力を処理する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param mealId
     *     食事ID
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    public String detail(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            long mealId, byte[] body) throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of());
        require(body == null);
        return foodApiService.success(meal(mealService.detail(seqUserId, mealId), true));
    }

    /**
     * 食事更新の認可と入出力を処理する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param mealId
     *     食事ID
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    public String update(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            long mealId, String contentType, byte[] body) throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of());
        var fields = fields(foodApiService.read(contentType, body, Object.class),
                "revision", "date", "meal_type", "memo", "items");
        return foodApiService.success(mealService.update(seqUserId, mealId, id(fields.get("revision")), input(fields, true)));
    }

    /**
     * 食事削除の認可と入出力を処理する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param mealId
     *     食事ID
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    public String delete(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            long mealId, byte[] body) throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of("revision"));
        require(body == null);
        mealService.delete(seqUserId, mealId, Long.parseLong(foodApiService.digits(query, "revision")));
        return DELETED;
    }

    /**
     * 食事再利用の認可と入出力を処理する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param mealId
     *     食事ID
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    public String reuse(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            long mealId, String contentType, byte[] body) throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of());
        var fields = fields(foodApiService.read(contentType, body, Object.class), "date", "meal_type");
        var draft = mealService.reuse(seqUserId, mealId, foodApiService.date(fields.get("date")),
                text(fields.get("meal_type")));
        return foodApiService.success(Map.of("date", draft.date(), "meal_type", draft.mealType(),
                "source", foodApiService.calculated(draft.source()), "items", draft.items().stream().map(this::candidate).toList()));
    }

    /**
     * よく利用する食品一覧取得の認可と入出力を処理する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    public String favorites(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            byte[] body) throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of("page"));
        require(body == null);
        var result = mealService.favorites(seqUserId, page(query));
        return foodApiService.success(Map.of("source", foodApiService.source(result.source()),
                "items", result.items().stream().map(this::favorite).toList(),
                "page", result.page(), "has_next", result.hasNext()));
    }

    /**
     * よく利用する食品登録の認可と入出力を処理する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param foodNo
     *     食品番号
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    public String register(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            String foodNo, String contentType, byte[] body) throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of());
        var fields = fields(foodApiService.read(contentType, body, Object.class), "version_id");
        mealService.register(seqUserId, foodNo, id(fields.get("version_id")));
        return foodApiService.success(Map.of("food_no", foodNo, "registered", true));
    }

    /**
     * よく利用する食品解除の認可と入出力を処理する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param apiKey
     *     本人の外部キー
     * @param query
     *     クエリ項目
     * @param foodNo
     *     食品番号
     * @param body
     *     要求本文
     * @throws BaseException
     *     利用が許可されない場合
     * @return 一般APIの正常応答
     */
    public String unregister(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            String foodNo, byte[] body) throws BaseException {
        foodApiService.authorize(seqUserId, apiKey, query, Set.of());
        require(body == null);
        mealService.unregister(seqUserId, foodNo);
        return DELETED;
    }

    /**
     * 食事の一覧と詳細で必要な情報を選択する。
     *
     * @param meal
     *     食事
     * @param full
     *     明細とメモを含めるか
     * @return 公開項目
     */
    private Map<String, Object> meal(MealRecord meal, boolean full) {
        var data = new LinkedHashMap<String, Object>();
        data.put("meal_id", meal.mealId());
        data.put("revision", meal.revision());
        data.put("date", meal.date());
        data.put("meal_type", meal.mealType());
        data.put("totals", meal.totals());
        data.put("sources", meal.sources().stream().map(foodApiService::calculated).toList());
        if (full) {
            data.put("memo", meal.memo());
            data.put("items", meal.items());
        } else {
            data.put("food_names", meal.items().stream().map(item -> item.food().foodName()).toList());
        }
        return data;
    }

    /**
     * 再利用できる食品だけに現行版の成分を付ける。
     *
     * @param item
     *     下書きの明細
     * @return 再利用候補
     */
    private Map<String, Object> candidate(Candidate item) {
        var row = new LinkedHashMap<String, Object>();
        row.put("food_no", item.foodNo());
        row.put("weight_g", item.weightG());
        row.put("previous_version_id", item.previousVersionId());
        row.put("previous_name", item.previousName());
        row.put("available", item.available());
        if (item.available()) {
            row.put("food", item.food());
            row.put("nutrients", item.nutrients());
        }
        return row;
    }

    /**
     * 廃止食品には登録時の名称だけを付ける。
     *
     * @param item
     *     よく利用する食品
     * @return 選択候補
     */
    private Map<String, Object> favorite(Favorite item) {
        var row = new LinkedHashMap<String, Object>();
        row.put("food_no", item.foodNo());
        row.put("registered_name", item.registeredName());
        row.put("available", item.available());
        if (item.available()) {
            row.put("food", item.food());
        }
        return row;
    }

    /**
     * 入力可能な食品番号、版、重量と既存の明細IDだけを共通業務へ渡す。
     *
     * @param fields
     *     食事の項目
     * @param editing
     *     更新であればtrue
     * @return 食事入力
     * @throws FoodSelectionException
     *     明細が配列でない場合
     */
    private Input input(Map<?, ?> fields, boolean editing) {
        if (!(fields.get("items") instanceof List<?> items)) {
            throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
        }
        return new Input(foodApiService.date(fields.get("date")), text(fields.get("meal_type")),
                fields.containsKey("memo") ? text(fields.get("memo")) : null,
                items.stream().map(item -> selection(item, editing)).toList());
    }

    /**
     * 文字列や浮動小数点への暗黙変換を避けて明細を読む。
     *
     * @param item
     *     明細のJSON
     * @param editing
     *     更新であればtrue
     * @return 明細の入力
     */
    private Selection selection(Object item, boolean editing) {
        var row = fields(item, "detail_id", "food_no", "version_id", "weight_g");
        Long detailId = null;
        if (row.containsKey("detail_id")) {
            require(editing);
            detailId = id(row.get("detail_id"));
        }
        var weight = row.get("weight_g");
        require(weight instanceof Number);
        return new Selection(detailId, text(row.get("food_no")), id(row.get("version_id")),
                new BigDecimal(weight.toString()));
    }

    /**
     * 未定義項目とオブジェクト以外を拒否する。
     *
     * @param value
     *     入力
     * @param allowed
     *     許可する項目名
     * @return 検査済みの項目
     * @throws FoodSelectionException
     *     項目が許可されない場合
     */
    private Map<?, ?> fields(Object value, String... allowed) {
        if (value instanceof Map<?, ?> fields && Set.of(allowed).containsAll(fields.keySet())) {
            return fields;
        }
        throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
    }

    /**
     * 64ビットを超える値や小数の識別子を拒否する。
     *
     * @param value
     *     入力値
     * @return 整数値
     */
    private long id(Object value) {
        require(value instanceof Integer || value instanceof Long);
        return ((Number) value).longValue();
    }

    /**
     * 文字列以外を拒否する。
     *
     * @param value
     *     入力値
     * @return 入力文字列
     */
    private String text(Object value) {
        require(value instanceof String);
        return (String) value;
    }

    /**
     * 省略時は先頭ページとする。
     *
     * @param query
     *     クエリ項目
     * @return ページ番号
     */
    private int page(MultiValueMap<String, String> query) {
        return query.containsKey("page") ? Integer.parseInt(foodApiService.digits(query, "page")) : 0;
    }

    /**
     * 形式違反の情報を応答やログに含めない。
     *
     * @param valid
     *     検証結果
     * @throws FoodSelectionException
     *     要求形式に違反した場合
     */
    private void require(boolean valid) {
        if (!valid) {
            throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
        }
    }
}
