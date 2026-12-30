package jp.co.ha.dashboard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

import jp.co.ha.common.config.BedrockConfig;

/**
 * ダッシュボードアプリケーション起動クラス
 *
 * @version 1.0.0
 */
@SpringBootApplication
@Import(BedrockConfig.class)
public class Application {

    /**
     * 健康管理ダッシュボードを起動する。
     *
     * @param args
     *     アプリケーションの起動時に渡すコマンドライン引数
     */
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

}
