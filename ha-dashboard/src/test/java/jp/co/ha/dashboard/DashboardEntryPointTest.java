package jp.co.ha.dashboard;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;

import jp.co.ha.common.web.view.BreadcrumbView.Breadcrumb;
import jp.co.ha.dashboard.view.DashboardBreadcrumbViewFactory;
import jp.co.ha.dashboard.view.DashboardView;

/**
 * ダッシュボードの起動クラスと画面ナビゲーションの契約を検証する。
 *
 * @version 1.0.0
 */
public class DashboardEntryPointTest {

    /**
     * Spring Boot起動時にダッシュボード自身の構成と引数を渡すことを確認する。
     */
    @Test
    void startsDashboardWithTheSuppliedArguments() {
        String[] args = { "--spring.profiles.active=test" };
        try (var spring = mockStatic(SpringApplication.class)) {
            Application.main(args);
            spring.verify(() -> SpringApplication.run(Application.class, args));
        }
    }

    /**
     * 健康情報詳細のパンくずが親画面へ戻れる構造を持つことを確認する。
     */
    @Test
    void linksDetailToTheHealthInfoListAndTop() {
        var detail = DashboardView.HEALTH_INFO_REF_DETAIL;
        var breadcrumbs = detail.getBreadcrumbView().getBreadcrumbList();

        assertEquals("healthinforeference/detail", detail.getName());
        assertEquals("/healthinforeference/detail", detail.getRedirectPath());
        assertEquals(
                List.of("/top", "/healthinforeference/index",
                        "/healthinforeference/detail"),
                breadcrumbs.stream().map(Breadcrumb::getUrl).toList());
        assertEquals(List.of(false, false, true),
                breadcrumbs.stream().map(Breadcrumb::isCurrent).toList());
        assertTrue(DashboardBreadcrumbViewFactory.getDefault().getBreadcrumbList()
                .isEmpty());
    }
}
