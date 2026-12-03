package jp.co.ha.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 健康管理APIを提供するSpring Bootアプリケーションのエントリーポイント。
 *
 * @version 1.0.0
 */
@SpringBootApplication
public class Application {

    /**
     * 起動引数をSpring Bootに渡して健康管理APIを起動する。
     *
     * @param args
     *     Spring Bootに渡すコマンドライン引数
     */
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

}
