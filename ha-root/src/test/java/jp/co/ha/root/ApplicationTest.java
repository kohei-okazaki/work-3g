package jp.co.ha.root;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mockStatic;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.Import;

import jp.co.ha.business.config.BusinessConfig;
import jp.co.ha.common.config.CommonConfig;
import jp.co.ha.db.config.DbConfig;
import jp.co.ha.root.config.RootConfig;

/**
 * 管理者APIの起動引数と共通モジュールの構成を検証する。
 *
 * @version 1.0.0
 */
public class ApplicationTest {

    /**
     * 起動引数をSpring Bootに渡すことを外部サービスの起動なしで確認する。
     */
    @Test
    void delegatesMainToSpringBoot() {
        assertNotNull(Application.class.getAnnotation(SpringBootApplication.class));
        String[] arguments = { "--spring.profiles.active=test" };

        try (MockedStatic<SpringApplication> springApplication = mockStatic(SpringApplication.class)) {
            Application.main(arguments);

            springApplication.verify(() -> SpringApplication.run(Application.class, arguments));
        }
    }

    /**
     * 管理者APIが業務、DB、共通ライブラリの各Spring構成を取り込むことを確認する。
     */
    @Test
    void importsRequiredModuleConfigurations() {
        assertEquals(Set.of(BusinessConfig.class, DbConfig.class, CommonConfig.class),
                Set.of(RootConfig.class.getAnnotation(Import.class).value()));
    }
}
