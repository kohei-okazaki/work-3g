package jp.co.ha.business.db.crud;

import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;

/**
 * 更新日の前後と目標が分析の無効化に反映されることを検査する。
 *
 * @version 1.0.0
 */
public class AiHealthInvalidationServiceTest {

    /** 日付変更の判定時刻 */
    private static final LocalDateTime NOW = LocalDateTime.of(2024, 5, 30, 0, 0);
    /** 日本時間の判定時計 */
    private static final Clock CLOCK = Clock.fixed(NOW.atZone(ZoneId.of("Asia/Tokyo")).toInstant(), ZoneId.of("Asia/Tokyo"));

    /** 比較期間の変更、同日の更新と目標の旧適用日を照合する。 */
    @Test
    void invalidatesPreviousAndCurrentDates() {
        var analyses = mock(AiHealthAnalysisMapper.class);
        var service = new AiHealthInvalidationService(analyses, CLOCK);
        var day = NOW.toLocalDate();
        var measurement = new HealthInfo();
        measurement.setSeqUserId(7L);
        measurement.setHealthInfoRegDate(NOW);
        service.measurement(measurement);
        service.measurement(null);
        service.measurement(new HealthInfo());
        service.changed(7, day, day);
        service.changed(7, day, day.minusDays(1));
        service.goals(7, day);
        service.goals(7, null);
        verify(analyses, times(3)).invalidatePeriod(7, day, NOW);
        verify(analyses).invalidatePeriod(7, day.minusDays(1), NOW);
        verify(analyses).invalidateGoals(7, day, NOW);
        verify(analyses).invalidateGoals(7, LocalDate.of(1000, 1, 1), NOW);
    }
}
