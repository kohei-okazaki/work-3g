package jp.co.ha.business.healthinfo.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.db.crud.BmiRangeMtSearchService;
import jp.co.ha.business.db.crud.HealthInfoFileSettingSearchService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthinfo.calculator.HealthMeasurementCalculator;
import jp.co.ha.business.healthinfo.validator.HealthSubmissionValidator;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.mapper.HealthApiKeyMapper;

/**
 * 所有者と登録時の計算条件の回帰テスト。
 *
 * @version 1.0.0
 */
public class HealthRecordServiceTest {

    /**
     * 無効な一般利用者、異なる APIキーと異なる所有者を拒否する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void validatesApiAccessAndOwner() throws Exception {
        var users = mock(DashboardUserService.class);
        var keys = mock(HealthApiKeyMapper.class);
        String key = "a".repeat(64);
        var access = new HealthApiAccessServiceImpl(users, keys);
        assertThrows(BusinessException.class, () -> access.checkApiUse(4L, key, false));
        var user = new DashboardUserInfo();
        when(keys.findExternalDigest(4L)).thenReturn(HexFormat.of().formatHex(HealthApiKeyDigest.of(key)));
        when(users.findApiUsableById(4L)).thenReturn(Optional.of(user));
        assertThrows(ApiException.class, () -> access.checkApiUse(4L, "b".repeat(64), false));
        access.checkApiUse(4L, key, false);
        var owner = new BaseAppApiResponse.DashboardUserResponse(4L);
        var response = new HealthInfoRegistApiResponse();
        response.setDashboardUserResponse(owner);
        HealthSubmissionValidator.verifyOwner(response, 4L);
        assertThrows(BusinessException.class, () -> HealthSubmissionValidator.verifyOwner(response, 5L));
        var mismatch = assertThrows(HealthSubmissionValidator.RowOwnerMismatchException.class,
                () -> HealthSubmissionValidator.verifyRow("5", 4L, 2));
        assertEquals(2, mismatch.getLine());
        HealthSubmissionValidator.verifyRow("4", 4L, 2);
    }

    /**
     * ユーザIDと健康情報IDが一致する一件のみ取得する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void rejectsMissingOrAmbiguousRecords() throws Exception {
        var search = mock(HealthInfoSearchService.class);
        var records = new HealthRecordServiceImpl(search);
        var history = new HealthHistoryServiceImpl(search, null);
        assertThrows(BusinessException.class, () -> records.requireRecord(5L, 4L));
        assertThrows(BusinessException.class, () -> history.forDownload(5L, 4L));
        var row = new HealthInfo();
        when(search.findByHealthInfoIdAndSeqUserId(5L, 4L)).thenReturn(List.of(row, row));
        assertThrows(BusinessException.class, () -> records.requireRecord(5L, 4L));
        when(search.findByHealthInfoIdAndSeqUserId(5L, 4L)).thenReturn(List.of(row));
        assertSame(row, records.requireRecord(5L, 4L));
        assertEquals(List.of(row), history.forDownload(5L, 4L));
    }

    /**
     * BMI 下限を含み、対象がない場合は計算と更新をしない。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void selectsRangeAndRecalculatesOnlyForOwner() throws Exception {
        var create = mock(HealthInfoWriteService.class);
        var search = mock(HealthInfoSearchService.class);
        var update = mock(HealthInfoWriteService.class);
        var log = mock(ApiLogComponent.class);
        var ranges = mock(BmiRangeMtSearchService.class);
        var client = mock(BasicHealthInfoCalcApiComponent.class);
        var calculator = new HealthMeasurementCalculator(ranges, client);
        var registration = new HealthRegistrationServiceImpl(log, calculator, create);
        var edit = new HealthRevisionServiceImpl(log, calculator, search, update);
        var height = new BigDecimal("170");
        var weight = new BigDecimal("72.25");
        assertFalse(edit.revise(2L, 4L, height, weight, value -> value));
        verifyNoInteractions(log, client, update);
        when(log.transactionId()).thenReturn("tx");
        when(client.callBasicHealthInfoCalcApi(any(), eq("tx"))).thenReturn(calculatedHealthInfo());
        when(search.findByHealthInfoIdAndSeqUserId(2L, 4L)).thenReturn(java.util.List.of(new HealthInfo()));
        assertThrows(BusinessException.class,
                () -> registration.register(4L, height, weight, registration.transactionId(), new BodyComposition(null, null, null)));
        assertThrows(BusinessException.class, () -> edit.revise(2L, 4L, height, weight, value -> value));
        verifyNoInteractions(update, create);
        when(ranges.findAll()).thenReturn(List.of(bmiRange(1, 18, 25), bmiRange(2, 25, 30)));
        var row = registration.register(4L, height, weight, "tx",
                new BodyComposition(BigDecimal.TEN, null, null));
        assertEquals(BigDecimal.TEN, row.getBodyFatPercentage());
        assertEquals(4L, row.getSeqUserId());
        assertEquals(2L, row.getSeqBmiRangeMtId());
        assertFalse(row.getDeleteFlag());
        verify(create).create(row);
        assertTrue(edit.revise(2L, 4L, height, weight, value -> value));
        verify(update).update(argThat(saved -> saved.getSeqHealthInfoId() == 2L
                && saved.getSeqBmiRangeMtId() == 2L));
    }

    /**
     * 一覧・件数と詳細のすべてに所有者条件を適用する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void usesSamePeriodForListAndCount() throws Exception {
        var search = mock(HealthInfoSearchService.class);
        var settings = mock(HealthInfoFileSettingSearchService.class);
        var history = new HealthHistoryServiceImpl(search, settings);
        var date = LocalDate.of(2024, 2, 29);
        var dto = new HealthInfoReferenceDto();
        dto.setFromHealthInfoRegDate(date);
        dto.setToHealthInfoRegDate(date.plusDays(1));
        dto.setHealthInfoRegDateSelectFlag("1");
        history.find(dto, 4L, null);
        history.count(dto, 4L);
        verify(search).findBySeqUserIdBetweenHealthInfoRegDate(4L,
                DateTimeUtil.getStartDay(date), DateTimeUtil.getEndDay(date), null);
        verify(search).countBySeqUserIdBetweenHealthInfoRegDate(4L,
                DateTimeUtil.getStartDay(date), DateTimeUtil.getEndDay(date));
        dto.setHealthInfoRegDateSelectFlag("0");
        history.count(dto, 4L);
        verify(search).countBySeqUserIdBetweenHealthInfoRegDate(4L,
                DateTimeUtil.getStartDay(date), DateTimeUtil.getEndDay(date.plusDays(1)));
        dto.setSeqHealthInfoId(5L);
        history.find(dto, 4L, null);
        history.count(dto, 4L);
        history.detail(5L, 4L);
        history.latest(4L);
        verify(search).findByHealthInfoIdAndSeqUserId(5L, 4L);
        verify(search).countByHealthInfoIdAndSeqUserId(5L, 4L);
        verify(search).findHealthInfoDetail(5L, 4L);
        verify(search).findLatestBySeqUserId(4L);
        var setting = new HealthInfoFileSetting();
        when(settings.findById(4L)).thenReturn(Optional.of(setting));
        assertSame(setting, history.settings(4L));
    }

    /**
     * BMIが区分境界となる外部計算結果を作る。
     *
     * @return BMIと標準体重を設定した計算結果
     */
    private BasicHealthInfoCalcApiResponse calculatedHealthInfo() {
        var info = new BasicHealthInfoCalcApiResponse.BasicHealthInfo();
        info.setBmi(new BigDecimal("25.0"));
        info.setStandardWeight(new BigDecimal("63.58"));
        var response = new BasicHealthInfoCalcApiResponse();
        response.setBasicHealthInfo(info);
        return response;
    }

    /**
     * BMI区分マスタの範囲を組み立てる。
     *
     * @param seqBmiRangeMtId
     *     BMI範囲マスタID
     * @param minimum
     *     下限BMI
     * @param maximum
     *     上限BMI
     * @return マスタの1行
     */
    private BmiRangeMt bmiRange(long seqBmiRangeMtId, int minimum, int maximum) {
        var range = new BmiRangeMt();
        range.setSeqBmiRangeMtId(seqBmiRangeMtId);
        range.setRangeMin(minimum);
        range.setRangeMax(maximum);
        return range;
    }
}
