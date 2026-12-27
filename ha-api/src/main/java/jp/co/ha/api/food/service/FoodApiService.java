package jp.co.ha.api.food.service;

import static jp.co.ha.business.food.FoodSelectionException.Reason.INVALID;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.dto.FoodVersionInfo;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/**
 * 栄養操作の利用権限を確認してから入力を解釈し、公開項目だけを返す。
 *
 * @version 1.0.0
 */
@Service
public class FoodApiService {

    /** 問い合わせ本文の数値型、重複項目、余分な入力を厳密に扱う。 */
    private static final JsonMapper jsonMapper = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                    DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();
    /** 本人の外部キーと操作権限 */
    private final HealthApiAccessService healthApiAccessService;
    /** 画面と共通の検索・換算 */
    private final FoodReferenceService foodReferenceService;

    /**
     * 本人確認と食品参照を受け取る。
     *
     * @param healthApiAccessService
     *     本人の外部キーと操作権限
     * @param foodReferenceService
     *     食品の検索・換算
     */
    FoodApiService(HealthApiAccessService healthApiAccessService,
            FoodReferenceService foodReferenceService) {
        this.healthApiAccessService = healthApiAccessService;
        this.foodReferenceService = foodReferenceService;
    }

    /**
     * 食品群一覧を取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用権限がない場合
     */
    public String categories(long seqUserId, String apiKey,
            MultiValueMap<String, String> query) throws BaseException {
        authorize(seqUserId, apiKey, query, Set.of());
        var catalog = foodReferenceService.catalog();
        var categories = catalog.categories().stream()
                .map(row -> Map.of("category_code", row.categoryCode(), "category_name",
                        row.categoryName()))
                .toList();
        return success(
                Map.of("source", source(catalog.version()), "categories", categories));
    }

    /**
     * 食品名と食品群で検索する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用権限がない場合
     */
    public String search(long seqUserId, String apiKey,
            MultiValueMap<String, String> query) throws BaseException {
        authorize(seqUserId, apiKey, query,
                Set.of("name", "category_code", "page", "version_id"));
        int page = query.containsKey("page") ? Integer.parseInt(digits(query, "page"))
                : 0;
        var result = foodReferenceService.search(query.getFirst("name"),
                query.getFirst("category_code"),
                page, version(query));
        return success(Map.of("source", source(result.catalog().version()), "items",
                result.items(),
                "page", result.page(), "has_next", result.hasNext()));
    }

    /**
     * 選択時の版で基準成分を照会する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @param foodNo
     *     食品番号
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用権限がない場合
     */
    public String detail(long seqUserId, String apiKey,
            MultiValueMap<String, String> query,
            String foodNo) throws BaseException {
        authorize(seqUserId, apiKey, query, Set.of("version_id"));
        var serving = foodReferenceService.serving(foodNo, version(query),
                BigDecimal.valueOf(100));
        var data = new LinkedHashMap<String, Object>();
        data.put("source", source(serving.version()));
        data.put("food", serving.food());
        data.put("refuse_rate", serving.refuseRate());
        data.put("remarks", serving.remarks());
        data.put("nutrients", serving.baseNutrients());
        return success(data);
    }

    /**
     * 栄養素の名称、単位と精度を取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用権限がない場合
     */
    public String nutrients(long seqUserId, String apiKey,
            MultiValueMap<String, String> query) throws BaseException {
        authorize(seqUserId, apiKey, query, Set.of("version_id"));
        var definitions = foodReferenceService.definitions(version(query));
        var nutrients = definitions.nutrients().stream()
                .map(row -> Map.of("code", row.nutrientCode(), "name", row.nutrientName(),
                        "unit", row.unit(), "scale", row.displayScale(), "display_order",
                        row.displayOrder()))
                .toList();
        return success(
                Map.of("source", source(definitions.version()), "nutrients", nutrients));
    }

    /**
     * 指定した可食部の重量に換算する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     重複を含むクエリ
     * @param foodNo
     *     食品番号
     * @param contentType
     *     本文の形式
     * @param body
     *     選択時の版と摂取重量
     * @return 一般APIの正常応答
     * @throws BaseException
     *     利用権限がない場合
     * @throws FoodSelectionException
     *     本文の形式・項目または摂取量が不正な場合
     */
    public String calculate(long seqUserId, String apiKey,
            MultiValueMap<String, String> query,
            String foodNo, String contentType, byte[] body) throws BaseException {
        authorize(seqUserId, apiKey, query, Set.of());
        var input = read(contentType, body, Weight.class);
        var serving = foodReferenceService.serving(foodNo, input.versionId(),
                input.weightG());
        var source = calculated(serving.version());
        return success(Map.of("source", source, "food", serving.food(), "weight_g",
                serving.weightG(),
                "base_nutrients", serving.baseNutrients(), "nutrients",
                serving.nutrients()));
    }

    /**
     * 栄養操作の認可後にJSONの形式・重複・末尾を検査する。
     *
     * @param <T>
     *     入力型
     * @param contentType
     *     本文の形式
     * @param body
     *     要求本文
     * @param type
     *     入力先
     * @return 読み取った要求
     * @throws FoodSelectionException
     *     本文がないか不正な場合
     */
    <T> T read(String contentType, byte[] body, Class<T> type) {
        if (contentType == null || body == null
                || !MediaType.APPLICATION_JSON_VALUE
                        .equalsIgnoreCase(contentType.split(";", 2)[0].strip())) {
            throw new FoodSelectionException(INVALID);
        }
        T input;
        try {
            input = jsonMapper.readValue(body, type);
        } catch (@SuppressWarnings("unused") JacksonException e) {
            throw new FoodSelectionException(INVALID);
        }
        if (input == null) {
            throw new FoodSelectionException(INVALID);
        }
        return input;
    }

    /**
     * 本人の許可を確認後、未定義と重複の指定を拒否する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param apiKey
     *     提示されたAPIキー
     * @param query
     *     クエリ
     * @param allowed
     *     操作別の許可項目
     * @throws BaseException
     *     利用権限がない場合
     * @throws FoodSelectionException
     *     利用者ID、クエリの項目や指定回数が不正な場合
     */
    void authorize(long seqUserId, String apiKey, MultiValueMap<String, String> query,
            Set<String> allowed)
            throws BaseException {
        if (seqUserId <= 0) {
            throw new FoodSelectionException(INVALID);
        }
        healthApiAccessService.checkNutritionUse(seqUserId, apiKey);
        if (!allowed.containsAll(query.keySet())
                || query.values().stream().anyMatch(values -> values.size() != 1)) {
            throw new FoodSelectionException(INVALID);
        }
    }

    /**
     * 省略と書式違反を区別する。
     *
     * @param query
     *     事前に項目を確認したクエリ
     * @return 指定された版またはnull
     */
    Long version(MultiValueMap<String, String> query) {
        return query.containsKey("version_id") ? Long.valueOf(digits(query, "version_id"))
                : null;
    }

    /**
     * ページと版の書式を確認する。
     *
     * @param query
     *     指定されたクエリ
     * @param name
     *     ページまたは版の項目名
     * @return 半角数字
     * @throws FoodSelectionException
     *     数字以外を含むか空の場合
     */
    String digits(MultiValueMap<String, String> query, String name) {
        String value = Objects.requireNonNullElse(query.getFirst(name), "");
        if (!value.matches("[0-9]+")) {
            throw new FoodSelectionException(INVALID);
        }
        return value;
    }

    /**
     * 取込管理用の項目を除いた公開版と出典を組み立てる。
     *
     * @param version
     *     参照版
     * @return 出典
     */
    Map<String, Object> source(FoodVersionInfo version) {
        var data = new LinkedHashMap<String, Object>();
        data.put("version_id", version.versionId());
        data.put("edition", version.edition());
        data.put("updated_on", version.updatedOn());
        data.put("correction_date", version.correctionDate());
        data.put("correction_no", version.correctionNo());
        data.put("citation", version.citation());
        data.put("url", version.sourceUrl());
        return data;
    }

    /**
     * 重量換算の出典を示す。
     *
     * @param version
     *     参照版
     * @return 出典
     */
    Map<String, Object> calculated(FoodVersionInfo version) {
        var source = source(version);
        source.put("calculated", true);
        return source;
    }

    /**
     * 日付の形式と実在性を確認する。
     *
     * @param value
     *     日付文字列
     * @return 暦日
     * @throws FoodSelectionException
     *     実在しない日付の場合
     */
    LocalDate date(Object value) {
        try {
            if (!(value instanceof String date)
                    || !date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                throw new FoodSelectionException(INVALID);
            }
            return LocalDate.parse(date);
        } catch (@SuppressWarnings("unused") DateTimeParseException e) {
            throw new FoodSelectionException(INVALID);
        }
    }

    /**
     * 正常応答をJSONに変換する。
     *
     * @param data
     *     操作別の結果
     * @return 応答本文
     */
    String success(Object data) {
        return jsonMapper.writeValueAsString(Map.of("result", "0", "data", data));
    }

    /**
     * 重量換算要求。
     *
     * @param versionId
     *     選択時の版
     * @param weightG
     *     可食部の重量（g）
     * @version 1.0.0
     */
    private record Weight(Long versionId, BigDecimal weightG) {
    }
}
