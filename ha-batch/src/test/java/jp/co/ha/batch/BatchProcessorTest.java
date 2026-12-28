package jp.co.ha.batch;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import jp.co.ha.batch.analysis.DailyUserProcessor;
import jp.co.ha.batch.healthInfoMigrate.HealthInfoMigrateProcessor;
import jp.co.ha.batch.monthlyHealthInfoSummary.MonthlyHealthInfoSummaryProcessor;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 移行APIと月次・日次CSVに出力する値の対応と日付形式を検証する。
 *
 * @version 1.0.0
 */
public class BatchProcessorTest {

    /**
     * 移行設定を反映し、測定ごとに一明細だけを送信対象にする。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void migrateSingleMeasurement() throws Exception {
        HealthInfoProperties properties = mock();
        when(properties.trackApiDbMigrateFlg()).thenReturn(true, false);
        var processor = new HealthInfoMigrateProcessor(properties);
        var source = measurement();
        var request = processor.process(source);
        assertTrue(request.getMigrateFlg());
        assertEquals(11L, request.getSeqUserId());
        assertEquals(1, request.getHealthInfoList().size());
        var detail = request.getHealthInfoList().getFirst();
        assertEquals(22L, detail.getSeqHealthInfoId());
        assertEquals(source.getHeight(), detail.getHeight());
        assertEquals(source.getWeight(), detail.getWeight());
        assertEquals(source.getBodyFatPercentage(), detail.getBodyFatPercentage());
        assertEquals(source.getMuscleMass(), detail.getMuscleMass());
        assertEquals(source.getWaistCircumference(), detail.getWaistCircumference());
        assertEquals(source.getStandardWeight(), detail.getStandardWeight());
        assertEquals(source.getBmi(), detail.getBmi());
        assertEquals(source.getHealthInfoRegDate(), detail.getCreatedAt());
        assertFalse(processor.process(source).getMigrateFlg());
    }

    /**
     * 月次明細は測定値と判定区分を保持し、三種類の日時を秒まで出力する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void monthlyCsv() throws Exception {
        var source = measurement();
        var row = new MonthlyHealthInfoSummaryProcessor().process(source);
        assertEquals(11L, row.getSeqUserId());
        assertEquals(3L, row.getSeqBmiRangeMtId());
        assertEquals(source.getHeight(), row.getHeight());
        assertEquals(source.getWeight(), row.getWeight());
        assertEquals(source.getBodyFatPercentage(), row.getBodyFatPercentage());
        assertEquals(source.getMuscleMass(), row.getMuscleMass());
        assertEquals(source.getWaistCircumference(), row.getWaistCircumference());
        assertEquals(source.getStandardWeight(), row.getStandardWeight());
        assertEquals(source.getBmi(), row.getBmi());
        assertEquals("2024/02/29 09:05:01", row.getHealthInfoRegDate());
        assertEquals("2024/03/01 09:05:01", row.getRegDate());
        assertEquals("2024/03/01 10:05:01", row.getUpdateDate());
    }

    /**
     * ユーザの日付と日時を区別し、ファイル設定の未指定値を保持する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void dailyUserCsv() throws Exception {
        var user = new CompositeUser();
        user.setSeqUserId(7L);
        user.setGenderType(2);
        user.setBirthDate(LocalDate.of(2000, 2, 29));
        user.setPasswordExpire(LocalDate.of(2025, 1, 1));
        user.setRegDate(LocalDateTime.of(2024, 1, 2, 3, 4, 5));
        user.setUpdateDate(user.getRegDate().plusDays(1));
        user.setGoalWeight(BigDecimal.valueOf(61));
        user.setRemarks("test");
        user.setDeleteFlag(false);
        user.setHeaderFlag(true);
        user.setFooterFlag(false);
        user.setMaskFlag(true);
        var row = new DailyUserProcessor().process(user);
        assertEquals(7L, row.getSeqUserId());
        assertEquals(2, row.getGenderType());
        assertEquals("2000/02/29", row.getBirthDate());
        assertEquals("2025/01/01", row.getPasswordExpire());
        assertEquals("2024/01/02 03:04:05", row.getRegDate());
        assertEquals("2024/01/03 03:04:05", row.getUpdateDate());
        assertEquals(user.getGoalWeight(), row.getGoalWeight());
        assertEquals("test", row.getRemarks());
        assertFalse(row.getDeleteFlag());
        assertTrue(row.getHeaderFlag());
        assertFalse(row.getFooterFlag());
        assertTrue(row.getMaskFlag());
        assertNull(row.getEnclosureCharFlag());
    }

    /**
     * 測定日時と登録・更新日時が異なる明細を作成する。
     *
     * @return 変換元の健康情報
     */
    private HealthInfo measurement() {
        var item = new HealthInfo();
        item.setSeqUserId(11L);
        item.setSeqHealthInfoId(22L);
        item.setHeight(new BigDecimal("170.0"));
        item.setWeight(new BigDecimal("60.1"));
        item.setBodyFatPercentage(new BigDecimal("20.1"));
        item.setMuscleMass(new BigDecimal("28"));
        item.setWaistCircumference(new BigDecimal("80"));
        item.setBmi(new BigDecimal("20.8"));
        item.setStandardWeight(new BigDecimal("63.6"));
        item.setSeqBmiRangeMtId(3L);
        item.setHealthInfoRegDate(LocalDateTime.of(2024, 2, 29, 9, 5, 1));
        item.setRegDate(item.getHealthInfoRegDate().plusDays(1));
        item.setUpdateDate(item.getRegDate().plusHours(1));
        return item;
    }
}
