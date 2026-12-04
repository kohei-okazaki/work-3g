package jp.co.ha.common.db;

import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * データソースの生成に必要な jdbc.properties の接続設定。
 *
 * @param driverClassName
 *     JDBC ドライバーのクラス名
 * @param url
 *     データベースの接続 URL
 * @param username
 *     データベースの接続ユーザー名
 * @param password
 *     データベースの接続パスワード
 * @version 1.0.0
 */
@ConfigurationProperties("jdbc")
@Validated
public record JdbcProperties(
        @NotNull String driverClassName,
        @NotNull String url,
        @NotNull String username,
        @NotNull String password) {
}
