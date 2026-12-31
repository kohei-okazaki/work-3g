package jp.co.ha.batch;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Import;

import jp.co.ha.common.config.BedrockConfig;

/**
 * Batchアプリケーション起動クラス
 *
 * @version 1.0.0
 */
@SpringBootApplication
@Import(BedrockConfig.class)
@ConfigurationPropertiesScan(basePackages = "jp.co.ha.batch.base")
public class Application {

    /**
     * メイン処理
     *
     * @param args
     *     VM引数
     */
    public static void main(String[] args) {
        var application = SpringApplication.run(Application.class, args);
        // JobExecutionExitCodeGenerator の結果を単発タスクと起動シェルに返す。
        System.exit(SpringApplication.exit(application));
    }

}
