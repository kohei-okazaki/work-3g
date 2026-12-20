# 健康情報 API

- [機能の入口](README.md#実装とテストの入口) から対象の登録・照会処理をたどる。ヘッダーやパスの検証、利用可否、所有者の照合の順序を確認する。
- 応答を組み立てる処理では [OpenAPI](../ha-docs/content/03_design/02_api/openapi.yaml) と [HealthInfoOpenApiIntegrationTest](src/test/java/jp/co/ha/api/healthinfo/controller/HealthInfoOpenApiIntegrationTest.java) の正常・異常応答を照合する。
