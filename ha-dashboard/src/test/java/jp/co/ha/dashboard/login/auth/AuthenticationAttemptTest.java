package jp.co.ha.dashboard.login.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import jp.co.ha.business.user.service.impl.DashboardAuthenticationAttemptServiceImpl;
import jp.co.ha.dashboard.DashboardMySqlTest;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;

/**
 * 独立したサービスとトランザクションを専用MySQLに接続し、認証前の集計を検証する。
 *
 * @version 1.0.0
 */
@DashboardMySqlTest
public class AuthenticationAttemptTest {

    /** 集計時間の境界以外は実際のMapperで検証する。 */
    @MockitoSpyBean
    private UserRecoveryThrottleMapper mapper;
    /** 各タスク用にトランザクションを有効にした独立のサービスを生成する。 */
    @Autowired
    private AutowireCapableBeanFactory factory;

    /**
     * 異なる接続元とサービスが並行しても上限を超えず、次の時間枠で再開する。
     *
     * @throws Exception
     *     並行処理に失敗した場合
     */
    @Test
    void sharesReservationsAcrossTasks() throws Exception {
        var start = mapper.currentUtcTime().withMinute(0).withSecond(0).withNano(0);
        doReturn(start.plusMinutes(5).minusNanos(1000)).when(mapper).currentUtcTime();
        var first = factory.createBean(DashboardAuthenticationAttemptServiceImpl.class);
        var second = factory.createBean(DashboardAuthenticationAttemptServiceImpl.class);
        String address = "parallel@example.test";
        List<Future<Optional<LocalDateTime>>> calls = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(6)) {
            for (int index = 0; index < 12; index++) {
                var task = index % 2 == 0 ? first : second;
                String source = "192.0.2." + index;
                calls.add(pool.submit(() -> task.reserveLogin(address, source)));
            }
        }
        int accepted = 0;
        for (var call : calls) {
            var window = call.get();
            if (window.isPresent()) {
                assertEquals(start, window.get());
                accepted++;
            }
        }
        assertEquals(5, accepted);
        assertTrue(first.reserveLogin(" PARALLEL@example.test ", "192.0.2.50").isEmpty());
        doReturn(start.plusMinutes(5)).when(mapper).currentUtcTime();
        assertEquals(start.plusMinutes(5), second.reserveLogin(address, "192.0.2.50")
                .orElseThrow());
    }

    /** 同一IPで異なる一般利用者を試した場合も上限を適用し、他のIPと登録に波及させない。 */
    @Test
    void limitsSourcesIndependently() {
        doReturn(mapper.currentUtcTime()).when(mapper).currentUtcTime();
        var service = factory.createBean(DashboardAuthenticationAttemptServiceImpl.class);
        String source = "198.51.100.1";
        var window = service.reserveLogin("first@example.test", source).orElseThrow();
        for (int index = 1; index < 50; index++) {
            String address = "attempt" + index + "@example.test";
            assertTrue(service.reserveLogin(address, source).isPresent());
        }
        String other = "next@example.test";
        assertTrue(service.reserveLogin(other, source).isEmpty());
        assertTrue(service.reserveLogin(other, "198.51.100.2").isPresent());
        service.releaseLogin("first@example.test", source, window);
        assertTrue(service.reserveLogin(other, source).isPresent());
        assertTrue(service.reserveLogin(other, source).isEmpty());
        for (int i = 0; i < 3; i++) {
            assertTrue(service.allowRegistration(other, source));
        }
        assertFalse(service.allowRegistration(other, source));
    }
}
