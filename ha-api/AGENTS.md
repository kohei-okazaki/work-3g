# 健康情報 API

- [機能の入口](README.md#実装とテストの入口) から対象の登録・照会処理をたどる。ヘッダーやパスの検証、利用可否、所有者の照合の順序を確認する。

## ha-api 共通の入出力ルール

- OpenAPI の業務操作（HTTP メソッドとパスの組）ごとに `XxxApiController` と `XxxApiService` を1組作成する。Controller が公開する業務操作は1つとし、同じ機能・同じ接頭辞の API Service を1つだけ注入する。
- [健康情報登録](src/main/java/jp/co/ha/api/healthinfo/controller/HealthInfoRegistApiController.java) と [健康情報照会](src/main/java/jp/co/ha/api/healthinfo/controller/HealthInfoReferenceApiController.java) を参考に、`BaseAppApiController<Rq extends BaseAppApiRequest, Rs extends BaseAppApiResponse>` の型引数を指定して継承する。
- 業務 API ごとに `XxxApiRequest` と `XxxApiResponse` を [request](../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/request/) と [response](../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/response/) に作成する。この2クラスを基底 Controller の型引数に指定する。各 API Service は同じ型の組で [BaseAppApiService](src/main/java/jp/co/ha/api/common/BaseAppApiService.java) を実装する。
- Controller の各 API メソッドと例外ハンドラーは、`ResponseEntity<レスポンス型>` で HTTP ステータスと本文を返す。戻り値の型は [ApiArchitectureTest](src/test/java/jp/co/ha/api/ApiArchitectureTest.java) で検証する。
- Controller は `validate` の後に API Service の `checkRequest(request)` で利用可否を確認する。必要に応じて `validateInput` でクエリや本文を検証・変換し、`execute(request, response)` で専用の応答に結果を設定する。`ThrowableBiConsumer` は実装しない。運動・食品・食事・栄養の本文の変換は利用権限の確認後に行う。
- API Service は操作別のレスポンス型で正常応答を組み立てる。共通の業務処理は `ha-business` の機能用 Service に委譲する。
- Service でレスポンス用の JSON 文字列を生成してはならない。レスポンスオブジェクトの JSON への変換は Spring MVC に委ねる。
- 食事・よく利用する食品・栄養の操作を追加したら、[MealApiExceptionHandler](src/main/java/jp/co/ha/api/food/controller/MealApiExceptionHandler.java) の適用対象に含め、例外の本文が通知に渡らないことをテストする。
- 応答を組み立てる処理では [OpenAPI](../ha-docs/content/03_design/02_api/openapi.yaml) と [HealthInfoOpenApiIntegrationTest](src/test/java/jp/co/ha/api/healthinfo/controller/HealthInfoOpenApiIntegrationTest.java) の正常・異常応答を照合する。
