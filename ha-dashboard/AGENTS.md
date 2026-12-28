# 利用者向け画面

- 見た目・遷移を変更するときは[画面キャプチャの手順](../ha-docs/README.md#画面キャプチャの自動取得)に従い、対象の設計書と [Dashboard シナリオ](../ha-docs/screenshots/dashboard.mjs)を照合する。

- [画面別の実装](README.md#実装とテストの入口) と同じ機能のテンプレートを対にして確認する。認証や確認画面の変更では [DashboardCsrfWebTest](src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) と [DashboardPlaywrightIT](src/test/java/jp/co/ha/dashboard/DashboardPlaywrightIT.java) を参照する。
- 一括登録では [HealthInfoRegistrationServiceTest](src/test/java/jp/co/ha/dashboard/healthinfo/service/HealthInfoRegistrationServiceTest.java) で利用者取得、行の変換、送信の順序と失敗時の副作用を確認する。
