package jp.co.ha.api.food.service;

import static jp.co.ha.business.food.FoodSelectionException.Reason.INVALID;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.Set;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

import jp.co.ha.business.api.healthinfoapp.request.BaseAppApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.FoodSource;
import jp.co.ha.business.food.FoodSelectionException;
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
 * 食品・食事・栄養の各APIで利用権限を確認し、要求の形式と出典の表現を統一する。
 *
 * @version 1.0.0
 */
@Component
public class FoodApiSupport {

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
    /** 利用者と外部APIキーの照合 */
    private final HealthApiAccessService healthApiAccessService;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param healthApiAccessService
     *     利用者と外部APIキーの照合
     */
    public FoodApiSupport(HealthApiAccessService healthApiAccessService) {
        this.healthApiAccessService = healthApiAccessService;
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
     * 利用者本人に栄養操作が許可されていることを確認する。
     *
     * @param request
     *     利用者IDと外部キーを設定した要求
     * @throws BaseException
     *     利用権限がない場合
     * @throws FoodSelectionException
     *     利用者IDが不正な場合
     */
    void authorize(BaseAppApiRequest request) throws BaseException {
        if (request.getSeqUserId() <= 0) {
            throw new FoodSelectionException(INVALID);
        }
        healthApiAccessService.checkNutritionUse(request.getSeqUserId(), request.getApiKey());
    }

    /**
     * 認可後にクエリの未定義項目と重複指定を拒否する。
     *
     * @param query
     *     クエリ
     * @param allowed
     *     操作別の許可項目
     * @throws FoodSelectionException
     *     項目名や指定回数が不正な場合
     */
    void validateQuery(MultiValueMap<String, String> query, Set<String> allowed) {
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
     * @param calculated
     *     成分値を重量換算したか
     * @return 出典
     */
    FoodSource source(FoodVersionInfo version, boolean calculated) {
        return new FoodSource(version.versionId(), version.edition(), version.updatedOn(),
                version.correctionDate(), version.correctionNo(), version.citation(), version.sourceUrl(),
                calculated);
    }

    /**
     * 重量換算の出典を示す。
     *
     * @param version
     *     参照版
     * @return 出典
     */
    FoodSource calculated(FoodVersionInfo version) {
        return source(version, true);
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
}
