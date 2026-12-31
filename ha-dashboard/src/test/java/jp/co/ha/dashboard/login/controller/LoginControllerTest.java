package jp.co.ha.dashboard.login.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.ui.ExtendedModelMap;

import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.UserHealthGoalSelectService;
import jp.co.ha.business.healthinfo.service.HealthInfoCalcService;
import jp.co.ha.business.login.service.LoginOverviewService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.dashboard.aihealth.service.AiHealthDashboardService;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoGraphService;
import jp.co.ha.dashboard.login.dto.RecentRecord;
import jp.co.ha.dashboard.login.service.LoginService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * TOP画面で本人の測定履歴に応じた比較、登録案内、グラフの表示内容を検証する。
 *
 * @version 1.0.0
 */
public class LoginControllerTest {

    /** 本人の健康情報と当日の登録件数を返す検索先 */
    private HealthInfoSearchService healthInfoSearchService;
    /** TOP画面を表示する検証対象 */
    private LoginController controller;
    /** 認証済み利用者の画面要求 */
    private MockHttpServletRequest request;

    /** 目標体重を設定済みの本人の要求を用意する。 */
    @BeforeEach
    void setUp() {
        var principal = new DashboardAuthInfo(42L, 3L, Instant.now());
        request = new MockHttpServletRequest();
        request.setUserPrincipal(UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities()));
        var goals = mock(UserHealthGoalSelectService.class);
        var goal = new UserHealthGoal();
        goal.setWeight(new BigDecimal("60"));
        when(goals.findEnableById(42L)).thenReturn(Optional.of(goal));
        healthInfoSearchService = mock(HealthInfoSearchService.class);
        controller =
                new LoginController(
                        instantiateClass(getResolvableConstructor(LoginService.class),
                                instantiateClass(getResolvableConstructor(LoginOverviewService.class),
                                        healthInfoSearchService, goals, new HealthInfoCalcService(),
                                        mock(HealthInfoMapper.class)),
                                new HealthInfoGraphService(), mock(AiHealthDashboardService.class)));
    }

    /** 有効な登録がないときは未登録案内だけを表示し、目標との差分を計算しない。 */
    @Test
    void showsRegistrationNoticeWithoutComparisons() {
        var model = new ExtendedModelMap();
        assertEquals("login/top", controller.top(model, request));
        assertEquals("健康情報が未登録です。", model.get("latestHealthInfoNotExistMessage"));
        assertEquals("Y", model.get("needNotice"));
        assertEquals(List.of(), model.get("label"));
        assertEquals(new BigDecimal("60"), model.get("goalWeight"));
        assertFalse(model.containsAttribute("latest"));
        assertFalse(model.containsAttribute("goalDiff"));
        assertFalse(model.containsAttribute("status"));
        assertEquals(List.of(), model.get("recentRecords"));
    }

    /** 同日の登録を日時順で表示し、5行目の前回比に表示外の6件目を使う。 */
    @Test
    void reusesGraphForRecentRecords() {
        ArrayList<HealthInfo> history = new ArrayList<>();
        for (String weight : List.of("60.000", "60.004", "60.004", "61.500", "61.200", "61.123")) {
            var entry = new HealthInfo();
            entry.setSeqHealthInfoId((long) history.size() + 1);
            entry.setHealthInfoRegDate(LocalDateTime.of(2026, 1, 1, 12, 30 - history.size()));
            entry.setWeight(new BigDecimal(weight));
            entry.setBmi(new BigDecimal("22.215"));
            history.add(entry);
        }
        when(healthInfoSearchService.findBySeqUserId(eq(42L), any())).thenReturn(history);
        var model = new ExtendedModelMap();
        controller.top(model, request);
        verify(healthInfoSearchService).findBySeqUserId(eq(42L), any());
        assertEquals("60.0", model.get("goalWeightText"));
        assertEquals("22.2", model.get("bmiText"));
        assertEquals("—", model.get("standardWeightText"));
        assertEquals(history.reversed().stream().map(HealthInfo::getWeight).toList(), model.get("weight"));
        var rows = (List<?>) model.get("recentRecords");
        assertEquals(5, rows.size());
        assertEquals("-0.004", ((RecentRecord) rows.getFirst()).change());
        assertEquals("0.0", ((RecentRecord) rows.get(1)).change());
        assertEquals("61.2", ((RecentRecord) rows.getLast()).weight());
        assertEquals("+0.077", ((RecentRecord) rows.getLast()).change());
    }

    /**
     * 直近2件の差を符号付きで表示し、グラフは古い順にする。当日登録済みの案内は不要とする。
     *
     * @param previousWeight
     *     前回体重
     * @param status
     *     体重変化区分
     * @param difference
     *     表示用の体重差
     */
    @ParameterizedTest
    @CsvSource({ "66.50, 10, -1.5", "65.00, 20, 0.0", "64.00, 30, +1.0" })
    void comparesLatestMeasurements(BigDecimal previousWeight, String status, String difference) {
        var previous = new HealthInfo();
        previous.setSeqHealthInfoId(1L);
        previous.setWeight(previousWeight);
        previous.setHealthInfoRegDate(LocalDateTime.of(2024, 2, 28, 23, 59));
        var latest = new HealthInfo();
        latest.setSeqHealthInfoId(2L);
        latest.setWeight(new BigDecimal("65"));
        latest.setHealthInfoRegDate(LocalDateTime.of(2024, 2, 29, 0, 0));
        when(healthInfoSearchService.findBySeqUserId(eq(42L), any(SelectOption.class)))
                .thenReturn(List.of(latest, previous));
        when(healthInfoSearchService.countBySeqUserIdBetweenHealthInfoRegDate(eq(42L), any(), any())).thenReturn(1L);

        var model = new ExtendedModelMap();
        assertEquals("login/top", controller.top(model, request));

        assertSame(latest, model.get("latest"));
        assertEquals(new BigDecimal("-5"), model.get("goalDiff"));
        var rows = (List<?>) model.get("recentRecords");
        assertEquals(status, ((RecentRecord) rows.getFirst()).status());
        assertEquals(difference, ((RecentRecord) rows.getFirst()).change());
        assertNull(((RecentRecord) rows.getLast()).change());
        assertEquals(List.of(previousWeight, latest.getWeight()), model.get("weight"));
        assertEquals(List.of("2024/02/28 23:59:00", "2024/02/29 00:00:00"), model.get("label"));
        assertFalse(model.containsAttribute("needNotice"));
    }
}
