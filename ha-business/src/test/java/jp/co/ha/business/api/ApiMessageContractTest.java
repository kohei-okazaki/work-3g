package jp.co.ha.business.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoReferenceApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.node.request.BaseNodeApiRequest;
import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.request.BreathingCapacityCalcApiRequest;
import jp.co.ha.business.api.node.request.CalorieCalcApiRequest;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.api.node.response.BreathingCapacityCalcApiResponse;
import jp.co.ha.business.api.node.response.CalorieCalcApiResponse;
import jp.co.ha.business.api.root.request.BaseRootApiRequest;
import jp.co.ha.business.api.root.response.BaseRootApiResponse;
import jp.co.ha.business.api.track.request.BaseTrackApiRequest;
import jp.co.ha.business.api.track.request.HealthInfoMigrateApiRequest;
import jp.co.ha.business.api.track.response.BaseTrackApiResponse;
import jp.co.ha.business.api.track.response.HealthInfoMigrateApiResponse;
import jp.co.ha.business.healthInfo.type.GenderType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 外部APIとの境界でリクエストのフィールド名、応答コード、日時形式を維持することを検証する。
 *
 * @version 1.0.0
 */
public class ApiMessageContractTest {

    /** 各APIメッセージが宣言したJSON形式を確認するためのマッパー。 */
    private final JsonMapper json = JsonMapper.builder().build();

    /**
     * 健康情報登録と照会がHTTP本文の項目を読み取り、パスやヘッダに由来する認証情報を本文から設定しないことを検証する。
     */
    @Test
    void readsHealthRegistrationAndReferenceRequests() {
        var registration = json.readValue("""
                {"seqUserId":19,"apiKey":"test","height":171.5,"weight":63.2,"transaction_id":"tx-19","future":true}
                """, HealthInfoRegistApiRequest.class);
        var reference = json.readValue("""
                {"seqUserId":19,"apiKey":"test","seq_health_info_id":72,"future":true}
                """, HealthInfoReferenceApiRequest.class);

        assertNull(registration.getSeqUserId());
        assertNull(registration.getApiKey());
        assertEquals(new BigDecimal("171.5"), registration.getHeight());
        assertEquals(new BigDecimal("63.2"), registration.getWeight());
        assertEquals("tx-19", registration.getTransactionId());
        assertEquals(72L, reference.getSeqHealthInfoId());
        assertNull(reference.getSeqUserId());
    }

    /**
     * 健康情報の登録応答・照会応答が日時を同じ形式に整形して返すことを検証する。
     */
    @Test
    void writesRegistrationAndReferenceWithCompactDates() {
        var timestamp = LocalDateTime.of(2026, 5, 4, 3, 2, 1);
        var registrationInfo = new HealthInfoRegistApiResponse.HealthInfo();
        registrationInfo.setSeqHealthInfoId(72L);
        registrationInfo.setHealthInfoRegDate(timestamp);
        var registration = new HealthInfoRegistApiResponse();
        registration.setResultType(BaseAppApiResponse.ResultType.SUCCESS);
        registration.setHealthInfo(registrationInfo);

        var referenceInfo = new HealthInfoReferenceApiResponse.HealthInfo();
        referenceInfo.setSeqHealthInfoId(73L);
        referenceInfo.setHealthInfoRegDate(timestamp);
        var reference = new HealthInfoReferenceApiResponse();
        reference.setResultType(BaseAppApiResponse.ResultType.SUCCESS);
        reference.setHealthInfo(referenceInfo);

        JsonNode registrationBody = json.valueToTree(registration);
        JsonNode referenceBody = json.valueToTree(reference);
        assertEquals("0", registrationBody.get("result").asString());
        assertEquals("20260504030201", registrationBody.at("/health_info/reg_date").asString());
        assertEquals(72L, registrationBody.at("/health_info/seq_health_info_id").asLong());
        assertEquals("20260504030201", referenceBody.at("/health_info/reg_date").asString());
        assertEquals(73L, referenceBody.at("/health_info/seq_health_info_id").asLong());
        assertFalse(referenceBody.has("error"));
    }

    /**
     * NodeとRootのヘルスチェックは空の情報で要求でき、結果コードを解釈できることを検証する。
     */
    @Test
    void supportsHealthCheckWithoutPayload() {
        BaseNodeApiRequest node = new jp.co.ha.business.api.node.request.HealthCheckApiRequest();
        BaseRootApiRequest root = new jp.co.ha.business.api.root.request.HealthCheckApiRequest();
        assertEquals(0, json.valueToTree(node).size());
        assertEquals(0, json.valueToTree(root).size());
        assertEquals(BaseNodeApiResponse.Result.SUCCESS, BaseNodeApiResponse.Result.of("0"));
        assertEquals(BaseRootApiResponse.Result.SUCCESS, BaseRootApiResponse.Result.of("0"));
    }

    /**
     * アプリのヘルスチェックでも本文から認証情報を設定せず、拡張フィールドを許容することを検証する。
     */
    @Test
    void ignoresCredentialsInApplicationHealthCheckBody() {
        var request = json.readValue("""
                {"seqUserId":19,"apiKey":"test","future_field":"ignored"}
                """, jp.co.ha.business.api.healthinfoapp.request.HealthCheckApiRequest.class);
        assertNull(request.getSeqUserId());
        assertNull(request.getApiKey());
    }

    /**
     * 基礎健康情報、肺活量、カロリーの計算APIで公開フィールド名が保たれることを検証する。
     */
    @Test
    void writesNodeCalculationInputFields() {
        var basic = new BasicHealthInfoCalcApiRequest();
        basic.setHeight(new BigDecimal("171.5"));
        basic.setWeight(new BigDecimal("63.2"));
        var breathing = new BreathingCapacityCalcApiRequest();
        breathing.setAge(42);
        breathing.setGenderType(GenderType.FEMALE);
        breathing.setHeight(new BigDecimal("171.5"));
        var calorie = new CalorieCalcApiRequest();
        calorie.setGenderType(GenderType.MALE);
        calorie.setAge(42);
        calorie.setHeight(new BigDecimal("171.5"));
        calorie.setWeight(new BigDecimal("63.2"));
        calorie.setLifeWorkMetabolism(new BigDecimal("1.7"));

        JsonNode basicBody = json.valueToTree(basic);
        JsonNode breathingBody = json.valueToTree(breathing);
        JsonNode calorieBody = json.valueToTree(calorie);
        assertEquals(171.5, basicBody.get("height").asDouble());
        assertEquals(63.2, basicBody.get("weight").asDouble());
        assertEquals(42, breathingBody.get("age").asInt());
        assertTrue(breathingBody.has("gender"));
        assertEquals(1.7, calorieBody.get("life_work_metabolism").asDouble());
        assertEquals(63.2, calorieBody.get("weight").asDouble());
    }

    /**
     * Nodeの計算結果のネストと小数精度がデシリアライズ時に保持されることを検証する。
     */
    @Test
    void readsNestedNodeCalculationResults() {
        var basic = json.readValue("""
                {"basic_health_info":{"bmi":22.35,"standard_weight":62.15}}
                """, BasicHealthInfoCalcApiResponse.class);
        var breathing = json.readValue("""
                {"breathing_capacity_calc_result":{"predict_breathing_capacity":3201.25,
                "breathing_capacity_percentage":87.22},"user_data":{"age":42,"height":171.5}}
                """, BreathingCapacityCalcApiResponse.class);
        var calorie = json.readValue("""
                {"calorie_calc_result":{"base_metabolism":1490.11,"lost_calorie_per_day":2020.24},
                "user_data":{"age":42,"weight":63.2}}
                """, CalorieCalcApiResponse.class);

        assertEquals(new BigDecimal("22.35"), basic.getBasicHealthInfo().getBmi());
        assertEquals(new BigDecimal("3201.25"),
                breathing.getBreathingCapacityCalcResult().getPredictBreathingCapacity());
        assertEquals(42, breathing.getUserData().getAge());
        assertEquals(new BigDecimal("2020.24"), calorie.getCalorieCalcResult().getLostCaloriePerDay());
        assertEquals(new BigDecimal("63.2"), calorie.getUserData().getWeight());
    }

    /**
     * Track連携では未知フィールドを許容し、健康情報のIDと連携日時を公開形式で扱うことを検証する。
     */
    @Test
    void readsTrackUploadAndWritesSyncTime() {
        BaseTrackApiRequest message = json.readValue("""
                {"seq_user_id":38,"migrate_flg":true,"unused":"future",
                "health_infos":[{"seq_health_info_id":53,"bmi":22.35}]}
                """, HealthInfoMigrateApiRequest.class);
        var request = (HealthInfoMigrateApiRequest) message;
        assertTrue(request.getMigrateFlg());
        assertEquals(38L, request.getSeqUserId());
        assertEquals(53L, request.getHealthInfoList().getFirst().getSeqHealthInfoId());
        assertEquals(new BigDecimal("22.35"), request.getHealthInfoList().getFirst().getBmi());

        var response = new HealthInfoMigrateApiResponse();
        response.setId(53L);
        response.setSyncedAt(LocalDateTime.of(2026, 5, 4, 3, 2, 1));
        response.setResult(BaseTrackApiResponse.TrackApiResult.of("0"));
        JsonNode body = json.valueToTree(response);
        assertEquals(53L, body.get("id").asLong());
        assertEquals("2026/05/04 03:02:01", body.get("synced_at").asString());
        assertEquals(BaseTrackApiResponse.TrackApiResult.SUCCESS, response.getResult());
    }
}
