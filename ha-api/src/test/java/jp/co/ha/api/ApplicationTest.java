package jp.co.ha.api;

import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;

/**
 * APIアプリケーションの起動時に利用する構成クラスと引数を検証する。
 *
 * @version 1.0.0
 */
public class ApplicationTest {

    /**
     * 起動引数を維持したまま自身をSpring Bootに登録することを確認する。
     */
    @Test
    void passesApplicationClassAndArgumentsToSpringBoot() {
        String[] args = { "--spring.profiles.active=test" };
        try (var spring = mockStatic(SpringApplication.class)) {
            Application.main(args);
            spring.verify(() -> SpringApplication.run(Application.class, args));
        }
    }
}
