package jp.co.ha.dashboard;

import static org.junit.jupiter.api.Assertions.*;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import jp.co.ha.dashboard.login.controller.LoginController;

/**
 * ダッシュボードの起動構成でコントローラーとその依存Beanの組み立てを検証する。<br>
 * スケジューラーを置き換え、起動確認中の回復メール処理を抑止する。
 *
 * @version 1.0.0
 */
@DashboardMySqlTest
public class ApplicationStartupTest {

    /**
     * テスト専用MySQLに共通のマイグレーションがすべて適用されていることを確認する。
     *
     * @param flyway
     *     アプリケーションの起動時にスキーマを作成したFlyway
     */
    @Test
    void appliesAllMigrations(@Autowired Flyway flyway) {
        flyway.validate();
        var migrations = flyway.info();
        assertNotNull(migrations.current());
        assertEquals(0, migrations.pending().length);
    }

    /**
     * Webコンテキストの起動時にログインコントローラーを生成できることを確認する。
     *
     * @param controller
     *     Springが組み立てたログインコントローラー
     */
    @Test
    void startsWithController(@Autowired LoginController controller) {
        assertNotNull(controller);
    }
}
