package jp.co.ha.dashboard.aihealth.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import jp.co.ha.business.aihealth.service.AiHealthAnalysisHistoryService;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisService;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisService.Outcome;
import jp.co.ha.business.aihealth.service.AiHealthConsentService;
import jp.co.ha.business.aihealth.service.AiHealthRetention;
import jp.co.ha.dashboard.aihealth.form.AiHealthRunForm;
import jp.co.ha.dashboard.aihealth.form.AiHealthSettingsForm;
import jp.co.ha.db.dto.AiHealthAnalysisState;

/**
 * 処理結果ごとの案内、再送抑止、生成停止中の照会と設定を検証する。
 *
 * @version 1.0.0
 */
public class AiHealthDashboardServiceTest {

    /** 本人確認済みの分析条件 */
    private static final AiHealthRunForm FORM = new AiHealthRunForm(7, LocalDate.of(2026, 12, 31), 1L, true);
    /** 参照だけを受け付ける本人履歴 */
    private final AiHealthAnalysisHistoryService historyService = mock(AiHealthAnalysisHistoryService.class);
    /** 利用設定 */
    private final AiHealthConsentService consentService = mock(AiHealthConsentService.class);
    /** 呼出し回数の検査対象 */
    private final AiHealthAnalysisService analysisService = mock(AiHealthAnalysisService.class);
    /** 生成停止・スタブ履歴の環境 */
    private final AiHealthDashboardService dashboardService = new AiHealthDashboardService(
            historyService, consentService, analysisService,
            new AiHealthRetention(90, 30, 90, 13), new MockEnvironment().withProperty("aws.bedrock.stubflag", "true"),
            Clock.systemUTC());
    /** 案内だけを次のGETに渡す */
    private final RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

    /**
     * 回数・予算・入力・通信の失敗を区別し、回答の自動再生成を禁止する。
     *
     * @param code
     *     実行サービスの区分
     * @param expected
     *     画面に案内する内容
     */
    @ParameterizedTest
    @CsvSource({ "DAILY_LIMIT,翌日", "MONTHLY_BUDGET,翌月", "INSUFFICIENT_DATA,1日以上", "BUSY,処理中",
            "RESERVATION_REJECTED,利用枠", "INVALID_CONTENT,検証", "INVALID_FORMAT,検証", "PERIOD_CHANGED,対象",
            "DISABLED,利用設定", "COMMUNICATION_FAILED,通信", "MODEL_UNAVAILABLE,表示できません" })
    void explainsRejection(String code, String expected) {
        when(analysisService.manual(42, 7, FORM.end(), 1)).thenReturn(new Outcome(null, "SKIPPED", code, false, null));
        assertEquals("redirect:/ai-health?days=7", dashboardService.run(42, FORM, flash));
        assertTrue(flash.getFlashAttributes().get("problem").toString().contains(expected));
        verify(analysisService).manual(42, 7, FORM.end(), 1);
        verifyNoMoreInteractions(analysisService);
    }

    /** 実行結果と再利用の通知を区別し、リダイレクト先に回答や利用者IDを含めない。 */
    @Test
    void redirectsToSelectedPeriodAfterSuccess() {
        when(analysisService.manual(42, 7, FORM.end(), 1))
                .thenReturn(new Outcome(88L, "SUCCESS", null, false, null))
                .thenReturn(new Outcome(88L, "SUCCESS", null, true, null));
        assertEquals("redirect:/ai-health?days=7", dashboardService.run(42, FORM, flash));
        assertEquals("分析が完了しました。", flash.getFlashAttributes().get("notice"));
        var reused = new RedirectAttributesModelMap();
        assertEquals("redirect:/ai-health?days=7", dashboardService.run(42, FORM, reused));
        assertTrue(reused.getFlashAttributes().get("notice").toString().contains("再利用"));
        verify(analysisService, times(2)).manual(42, 7, FORM.end(), 1);
        verifyNoMoreInteractions(analysisService);
    }

    /** 未確認や欠落のある入力と、週間・月間以外の期間を許可しない。 */
    @Test
    void requiresCompleteConfirmation() {
        assertTrue(FORM.valid());
        assertFalse(new AiHealthRunForm(null, FORM.end(), 1L, true).valid());
        assertFalse(new AiHealthRunForm(8, FORM.end(), 1L, true).valid());
        assertFalse(new AiHealthRunForm(7, null, 1L, true).valid());
        assertFalse(new AiHealthRunForm(30, FORM.end(), null, true).valid());
        assertFalse(new AiHealthRunForm(30, FORM.end(), 1L, false).valid());
    }

    /** 定期設定の世代欠落・操作名の改変で現在の同意を更新しない。 */
    @Test
    void rejectsIncompleteSettings() {
        for (String operation : new String[] { "enable", "disable", "invalid" }) {
            var response = new RedirectAttributesModelMap();
            dashboardService.change(42, new AiHealthSettingsForm(operation, 1L, null, null, null), response);
            assertTrue(response.getFlashAttributes().containsKey("problem"));
            assertFalse(response.getFlashAttributes().containsKey("notice"));
        }
        verifyNoInteractions(consentService, analysisService);
    }

    /** 不明な結果の再確認先は本人限定のGETにし、障害の詳細を送らない。 */
    @Test
    void checksUnknownWithoutRetrying() {
        when(analysisService.manual(42, 7, FORM.end(), 1)).thenReturn(new Outcome(88L, "UNKNOWN", "RESULT_UNKNOWN", false, null));
        assertEquals("redirect:/ai-health/history/88", dashboardService.run(42, FORM, flash));
        when(historyService.state(42, 88)).thenReturn(Optional.of(
                new AiHealthAnalysisState(42, 88, 1, "UNKNOWN", "RESULT_UNKNOWN", 1, null, null, null)));
        var model = new ExtendedModelMap();
        dashboardService.detail(42, 88, model);
        assertEquals(true, model.get("pending"));
        assertTrue(model.get("problem").toString().contains("再送せず"));
        verify(analysisService).manual(42, 7, FORM.end(), 1);
        verifyNoMoreInteractions(analysisService);
    }

    /** 精算や保存中の障害で、再送も例外文の表示もしない。 */
    @Test
    void treatsStorageFailureAsUnknown() {
        when(analysisService.manual(42, 7, FORM.end(), 1)).thenThrow(new DataAccessResourceFailureException("fixture"));
        assertEquals("redirect:/ai-health?days=7", dashboardService.run(42, FORM, flash));
        var problem = flash.getFlashAttributes().get("problem").toString();
        assertTrue(problem.contains("再送せず"));
        assertFalse(problem.contains("fixture"));
        verify(analysisService).manual(42, 7, FORM.end(), 1);
    }

    /** 生成停止中は履歴の照会と利用停止が可能。設定の世代不一致は再確認へ戻す。 */
    @Test
    void readsAndStopsWhileDisabled() {
        var model = new ExtendedModelMap();
        dashboardService.index(42, "7", model);
        assertEquals(false, model.get("enabled"));
        assertEquals(true, model.get("sample"));
        verify(historyService).latestReport(42, "WEEKLY");
        dashboardService.change(42, new AiHealthSettingsForm("stop", 5L, null, null, null), flash);
        verify(consentService).stop(42, 5);
        doThrow(IllegalStateException.class).when(consentService).changeSchedule(42, 5, 4, true);
        dashboardService.change(42, new AiHealthSettingsForm("enable", 5L, 4L, null, null), flash);
        assertTrue(flash.getFlashAttributes().containsKey("problem"));
        verifyNoInteractions(analysisService);
    }
}
