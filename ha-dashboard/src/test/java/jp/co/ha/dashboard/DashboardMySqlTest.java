package jp.co.ha.dashboard;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.annotation.AliasFor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import jp.co.ha.business.api.slack.SlackApiComponent;

/**
 * 開発環境と同じMySQLイメージにha-dbのFlywayマイグレーションを適用する。<br>
 * テスト専用コンテナを使用し、回復メールの定期処理とSlackへの外部送信を抑止する。
 *
 * @version 1.0.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(classes = Application.class, properties = {
        "spring.main.allow-circular-references=false",
        "aws.bedrock.enabled=true",
        "aws.bedrock.stubflag=true",
        "spring.datasource.url=jdbc:tc:mysql:9.7.4.1-work3g.1:///work3g_dashboard_test",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "spring.datasource.username=",
        "spring.datasource.password=",
        "spring.datasource.hikari.minimum-idle=1",
        "spring.flyway.enabled=true"
})
@ActiveProfiles("local")
@MockitoBean(types = TaskScheduler.class)
@MockitoBean(types = SlackApiComponent.class, enforceOverride = true)
public @interface DashboardMySqlTest {

    /**
     * サーブレットの処理を直接検証するときだけ組み込みサーバーを起動する。
     *
     * @return テストで使用するWeb環境
     */
    @AliasFor(annotation = SpringBootTest.class, attribute = "webEnvironment")
    SpringBootTest.WebEnvironment webEnvironment() default SpringBootTest.WebEnvironment.MOCK;
}
