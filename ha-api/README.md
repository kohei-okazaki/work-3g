# ha-api

dev では [明示的に公開した場合](../ha-infra/terraform/README.md#検証から公開まで)だけ ALB から HTTP 8081 で受信します。Dashboard・Batch の内部通信は Cloud Map の HTTP 80、local は HTTP 8081 です。公開停止中も内部登録と監視を確認します。

## 概要
健康管理アプリのAPIプロジェクト

## 実装とテストの入口

[healthinfo](src/main/java/jp/co/ha/api/healthinfo/) の `controller` から `service` をたどる。API キーと対象利用者の照合は [HealthApiAccessService](../ha-business/src/main/java/jp/co/ha/business/healthinfo/service/HealthApiAccessService.java) にある。

登録は [HealthInfoRegistApiService](src/main/java/jp/co/ha/api/healthinfo/service/HealthInfoRegistApiService.java)、照会は [HealthInfoReferenceApiService](src/main/java/jp/co/ha/api/healthinfo/service/HealthInfoReferenceApiService.java) から業務処理をたどる。

配置と依存の検査は [ApiArchitectureTest](src/test/java/jp/co/ha/api/ApiArchitectureTest.java) で行う。[Java の検証手順](../ha-docs/verification.md) を参照する。

健康情報の所有者は一般利用者（DashboardUser）。登録・照会応答の `DashboardUserResponse` は公開 JSON の `user` に対応する。

## API一覧

- [食品検索・栄養成分の照会と換算](src/main/java/jp/co/ha/api/food/controller/FoodApiController.java)
    - `/api/{seq_user_id}` 配下の `GET /food-categories`、`GET /foods`、`GET /foods/{food_no}`、`GET /nutrients`、`POST /foods/{food_no}/calculate` を提供します。
    - [発行画面](../ha-docs/content/03_design/01_dashboard/設計書_1.4.2.健康情報APIキー管理画面.md)で栄養操作を許可した外部キーを使います。検索で得た版と食品番号を詳細・換算へ渡してください。[OpenAPI](../ha-docs/content/03_design/02_api/openapi.yaml) ・ [契約と認可のテスト](src/test/java/jp/co/ha/api/food/controller/FoodApiControllerTest.java)
- [食事とよく利用する食品](src/main/java/jp/co/ha/api/food/controller/MealApiController.java)
    - 同じ栄養操作の許可で `/api/{seq_user_id}/meals` と `/api/{seq_user_id}/favorite-foods` を利用できます。登録には食品番号、公開版 ID、可食部重量を指定します。更新・削除には取得時の `revision` が必要です。
    - 再利用では現行版の候補を返します。廃止食品を除くか選び直し、確認後に別の食事として登録してください。[9操作の契約試験](src/test/java/jp/co/ha/api/food/controller/MealApiControllerTest.java)

- [栄養情報の集計と目標管理](src/main/java/jp/co/ha/api/food/controller/NutritionApiController.java)
    - 栄養操作を許可した本人の外部キーで `/api/{seq_user_id}/nutrition` 配下の `GET /summary?period=WEEK&date=2024-02-29`、`GET /goals`、`PUT /goals` を利用できます。
    - 目標の更新時は4項目すべてを指定し、解除する項目には `null` を渡します。[適用日と算式](../ha-docs/content/03_design/00_共通仕様/栄養成分の換算と集計.md) ・ [契約試験](src/test/java/jp/co/ha/api/food/controller/NutritionApiControllerTest.java)

- [運動種目・実績の管理](src/main/java/jp/co/ha/api/workout/controller/WorkoutApiController.java)
    - `/api/{seq_user_id}/exercises` で種目の一覧・追加、`/api/{seq_user_id}/workouts` で実績の一覧・登録、末尾に実績 ID を付けて詳細・更新・削除を行います。
    - 運動操作を許可した外部キーが必要です。[OpenAPI](../ha-docs/content/03_design/02_api/openapi.yaml) と [契約テスト](src/test/java/jp/co/ha/api/workout/controller/WorkoutApiControllerTest.java) を参照してください。

- 健康情報登録API：
    - 概要：ユーザの健康情報を登録するAPI
    - URL：/api/{seq_user_id}/healthinfo
    - Method：POST

- 健康情報照会API：
    - 概要：ユーザの健康情報を参照するAPI
    - URL：/api/{seq_user_id}/healthinfo/{seq_health_info_id}
    - Method：GET

- ヘルスチェックAPI：
    - 概要：APIサーバ起動しているかをチェックするAPI
    - URL：/actuator/health/liveness
    - Method：GET

## ログ
- 文字コード：UTF-8
- 配置先：
    - local環境：/var/app/log/
    - dev環境：/var/app/log/
    - ファイル名：api-${log_level}.log
