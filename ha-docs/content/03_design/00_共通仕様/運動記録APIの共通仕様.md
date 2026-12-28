# 運動記録APIの共通仕様

[機能一覧](../機能一覧.md) ・ [要件 API-FR-006](../../01_requirements/02_api/要件定義書.md) ・ [基本設計](../../02_basic-design/02_api/健康情報API.md) ・ [OpenAPI の Workout](../02_api/openapi.yaml)

種目の参照・追加と運動実績の各操作は、[運動記録と分析機能](../01_dashboard/設計書_1.10.運動記録と分析機能.md)と同じデータを扱う。

操作別の [Controller](../../../../ha-api/src/main/java/jp/co/ha/api/workout/controller/) が要求を受け付け、対応する [API Service](../../../../ha-api/src/main/java/jp/co/ha/api/workout/service/) がAPIの利用可否を確認して応答を作る。所有者を限定した検索、入力検証、更新は [WorkoutService](../../../../ha-business/src/main/java/jp/co/ha/business/workout/service/WorkoutService.java) が行う。

## 1. 要求の受付と利用判定

```mermaid
sequenceDiagram
    participant C as 外部アプリ
    participant A as 運動記録API
    participant H as HealthApiAccessService
    participant W as WorkoutService
    C->>A: 利用者ID、Api-Key、操作別の要求
    A->>A: 利用者IDとApi-Keyの入力検証
    break 必須項目の欠落・型や長さの不正
        A-->>C: HTTP 400 CW0017
    end
    A->>H: checkWorkoutUse
    alt 利用者またはキーが無効・権限なし
        H-->>A: 利用不可
        A-->>C: HTTP 400 CW0017
    else 利用可能
        H-->>A: 照合完了
        opt 種目追加・実績登録・実績更新
            A->>A: JSON本文を入力型へ変換
        end
        A->>W: 本人のIDと操作別の入力を渡す
        alt 処理成功
            W-->>A: 検索結果・採番ID・処理完了
            A-->>C: HTTP 200
        else 入力違反・対象の不一致
            W-->>A: WorkoutException
            A-->>C: HTTP 400 CW0017
        end
    end
```

必須ヘッダーや必須の本文がない場合、パス変数を整数に変換できない場合は利用判定に進まない。Controller はパスの利用者IDとヘッダーの `Api-Key` を操作別の [リクエスト](../../../../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/request/) に設定し、健康情報の登録・照会と同じ [BaseAppApiController](../../../../ha-api/src/main/java/jp/co/ha/api/common/BaseAppApiController.java) で検証する。利用者IDは必須とし、キーは空白だけの値を許さず、長さを64（UTF-16コード単位）とする。キーの値は例外の詳細に含めない。

共通検証を通過した全操作で [HealthApiAccessService](../../../../ha-business/src/main/java/jp/co/ha/business/healthinfo/service/HealthApiAccessService.java) の `checkWorkoutUse` を呼ぶ。本文を受け取る操作では利用判定後に JSON を変換し、変換に失敗した場合は運動の共通業務を呼び出さない。例えば運動記録登録では、`checkRequest` による認可後、`validateInput` で変換した内容を [WorkoutRegistApiRequest](../../../../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/request/WorkoutRegistApiRequest.java) に設定し、`execute` が登録した実績IDを [WorkoutRegistApiResponse](../../../../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/response/WorkoutRegistApiResponse.java) に設定する。

1. `findApiUsableById` でパスの利用者を検索する。未削除で、パスワード有効期限が日本時間の当日以降であることを確認する。
2. キーの形式を確認し、[findWorkoutDigest](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/HealthApiKeyMapper.xml) で同じ利用者の `EXTERNAL_KEY = TRUE` かつ `WORKOUT_ALLOWED = TRUE` の行を取得する。認証世代が現在と一致し、有効期限がDBのUTC現在時刻より後であることを条件とする。
3. 提示されたキーのダイジェストを照合する。健康情報専用の外部キーと登録用一時キーでは利用できない。運動操作で一時キーは消費しない。

`HEALTH_API_KEY.WORKOUT_ALLOWED` の既定値は `FALSE` で、外部キーに限り `TRUE` を設定できる。既発行のキーに運動操作の権限は自動付与しない。再発行すると以前の外部キーは失効する。

## 2. 本文の変換と検証

[WorkoutJson](../../../../ha-business/src/main/java/jp/co/ha/business/api/workout/WorkoutJson.java) で本文を読み取る。項目名はスネークケースとし、`seq_user_id` などの未定義項目、本文全体の `null`、後続の別のJSON値、整数欄の小数や数値文字列を拒否する。

[WorkoutValidator](../../../../ha-business/src/main/java/jp/co/ha/business/workout/validator/WorkoutValidator.java) が各操作の入力条件を確認する。実績の登録と更新では、利用できる種目の一覧と全明細を照合してから書き込む。

## 3. 異常応答

`invalidRequest` は `WorkoutException`、`BaseException`、`ServletRequestBindingException`、`HttpMessageNotReadableException`、`MethodArgumentTypeMismatchException` をHTTP 400に変換する。キーの欠落・権限不足、入力違反、対象なし、他人の記録、削除済みの記録には同じ応答を返す。キーやメモ、例外本文は応答に含めない。

```json
{
  "result": "1",
  "error": {
    "code": "CW0017",
    "detail": "利用権限または運動の入力内容を確認してください。"
  }
}
```

## 4. 関連テスト

- [WorkoutApiControllerTest](../../../../ha-api/src/test/java/jp/co/ha/api/workout/controller/WorkoutApiControllerTest.java) で7操作の入出力とOpenAPIの照合、利用者検索前の入力検証、権限不足、一時キーの非消費、利用判定と本文変換の順序、不正な本文、対象なしを確認する。
- [WorkoutJsonTest](../../../../ha-business/src/test/java/jp/co/ha/business/api/workout/WorkoutJsonTest.java) と [WorkoutValidatorTest](../../../../ha-business/src/test/java/jp/co/ha/business/workout/validator/WorkoutValidatorTest.java) で変換と入力制約を確認する。
- [MySqlPersistenceIntegrationTest](../../../../ha-business/src/test/java/jp/co/ha/business/component/MySqlPersistenceIntegrationTest.java) で所有者の分離、ページ境界、更新失敗時の明細の復元を確認する。
