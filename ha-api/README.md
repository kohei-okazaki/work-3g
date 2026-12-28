# ha-api

dev では [明示的に公開した場合](../ha-infra/terraform/README.md#検証から公開まで)だけ ALB から HTTP 8081 で受信します。Dashboard・Batch の内部通信は Cloud Map の HTTP 80、local は HTTP 8081 です。公開停止中も内部登録と監視を確認します。

## 概要
健康管理アプリのAPIプロジェクト

## 実装とテストの入口

HTTP メソッドとパスの組ごとに Controller と同名の API Service を1組作る。各 Controller は [BaseAppApiController](src/main/java/jp/co/ha/api/common/BaseAppApiController.java) を直接継承し、専用の [Request](../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/request/) と [Response](../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/response/) を型引数に指定する。API Service は同じ型引数で [BaseAppApiService](src/main/java/jp/co/ha/api/common/BaseAppApiService.java) を実装する。

Controller と例外ハンドラーは `ResponseEntity<応答型>` を返す。Service が操作ごとに応答を組み立て、Spring MVC が JSON に変換する。例えば運動記録の照会は [WorkoutReferenceApiResponse](../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/response/WorkoutReferenceApiResponse.java) の `data` に結果を格納し、削除は [WorkoutDeleteApiResponse](../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/response/WorkoutDeleteApiResponse.java) で `result` だけを返す。

`validate` はパスの利用者IDとヘッダーの API キーを Request に設定して検証する。先頭の入力エラーだけを例外に変換し、API キーの値は詳細に含めない。[共通検証のテスト](src/test/java/jp/co/ha/api/common/BaseAppApiControllerTest.java) ・ [応答とログのテスト](src/test/java/jp/co/ha/api/ApplicationStartupTest.java)

各操作の API Service は `checkRequest` で API キーと利用者の照合を [HealthApiAccessService](../ha-business/src/main/java/jp/co/ha/business/healthinfo/service/HealthApiAccessService.java) に委譲する。運動の7操作は [操作別の Service](src/main/java/jp/co/ha/api/workout/service/) で運動操作の権限を確認し、許可された場合だけ JSON 本文を変換する。食品・食事・栄養は [FoodApiSupport](src/main/java/jp/co/ha/api/food/service/FoodApiSupport.java) で認可し、クエリと本文を検証する。クエリや本文の変換が必要な場合は認可後に `validateInput` を呼ぶ。Controller が用意した専用の応答に `execute(request, response)` が処理結果を設定する。

登録は [HealthInfoRegistApiService](src/main/java/jp/co/ha/api/healthinfo/service/HealthInfoRegistApiService.java)、照会は [HealthInfoReferenceApiService](src/main/java/jp/co/ha/api/healthinfo/service/HealthInfoReferenceApiService.java) から業務処理をたどる。

配置と依存の検査は [ApiArchitectureTest](src/test/java/jp/co/ha/api/ApiArchitectureTest.java) で行う。[Java の検証手順](../ha-docs/verification.md) を参照する。

健康情報の所有者は一般利用者（DashboardUser）。登録・照会応答の `DashboardUserResponse` は公開 JSON の `user` に対応する。

## API一覧

- [食品検索・栄養成分の照会と換算](src/main/java/jp/co/ha/api/food/controller/)
    - `/api/{seq_user_id}` 配下の `GET /food-categories`、`GET /foods`、`GET /foods/{food_no}`、`GET /nutrients`、`POST /foods/{food_no}/calculate` を提供します。
    - [発行画面](../ha-docs/content/03_design/01_dashboard/設計書_1.4.2.健康情報APIキー管理画面.md)で栄養操作を許可した外部キーを使います。検索で得た食品番号を詳細・換算へ渡してください。[OpenAPI](../ha-docs/content/03_design/02_api/openapi.yaml) ・ [契約と認可のテスト](src/test/java/jp/co/ha/api/food/controller/FoodApiControllerTest.java)
- [食事とよく利用する食品](src/main/java/jp/co/ha/api/food/controller/)
    - 同じ栄養操作の許可で `/api/{seq_user_id}/meals` と `/api/{seq_user_id}/favorite-foods` を利用できます。登録には食品番号、詳細・換算・再利用で得た `selection_hash`、可食部重量を指定します。更新・削除には取得時の `revision` が必要です。残す明細は確認値の代わりに `detail_id` を指定します。[旧 API からの変更点](../ha-docs/content/03_design/00_共通仕様/食品と栄養管理APIの共通仕様.md#クライアントの切替)を参照してください。
    - 再利用では現在の候補を返します。廃止食品を除くか選び直し、確認後に別の食事として登録してください。[9操作の契約試験](src/test/java/jp/co/ha/api/food/controller/MealApiControllerTest.java)

- [栄養情報の集計と目標管理](src/main/java/jp/co/ha/api/food/controller/)
    - 栄養操作を許可した本人の外部キーで `/api/{seq_user_id}/nutrition` 配下の `GET /summary?period=WEEK&date=2024-02-29`、`GET /goals`、`PUT /goals` を利用できます。
    - 目標の更新時は4項目すべてを指定し、解除する項目には `null` を渡します。[適用日と算式](../ha-docs/content/03_design/00_共通仕様/栄養成分の換算と集計.md) ・ [契約試験](src/test/java/jp/co/ha/api/food/controller/NutritionApiControllerTest.java)

- [運動種目・実績の管理](src/main/java/jp/co/ha/api/workout/controller/)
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
