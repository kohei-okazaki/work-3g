package jp.co.ha.business.io.file.properties;

import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;
import org.springframework.validation.annotation.Validated;

/**
 * 健康情報処理が参照するファイル格納先と各サービスの接続設定を保持する。
 *
 * @param referenceFilePath
 *     照会ファイル格納パス
 * @param healthinfoNodeApiUrl
 *     NodeAPIの基底URL
 * @param healthInfoDashboardUrl
 *     健康情報ダッシュボードの基底URL
 * @param healthInfoApiUrl
 *     健康情報APIの基底URL
 * @param rootApiUrl
 *     管理者用APIの基底URL
 * @param trackApiUrl
 *     健康情報蓄積APIの基底URL
 * @param trackApiDbMigrateFlg
 *     健康情報蓄積API DB移行フラグ
 * @version 1.0.0
 */
@ConfigurationProperties
@Validated
public record HealthInfoProperties(
        @Name("reference.file.path") @NotNull String referenceFilePath,
        @Name("healthinfo.node.api.url") @NotNull String healthinfoNodeApiUrl,
        @Name("healthinfo.dashboard.url") @NotNull String healthInfoDashboardUrl,
        @Name("healthinfo.api.url") @NotNull String healthInfoApiUrl,
        @Name("root.api.url") @NotNull String rootApiUrl,
        @Name("healthinfo.track.api.url") @NotNull String trackApiUrl,
        @Name("healthinfo.track.api.db.migrate.flg") @NotNull Boolean trackApiDbMigrateFlg) {
}
