# 一般 API の入出力の統一計画

[受入条件](spec.md)に従い、1操作につき Controller と API Service を1組ずつ配置する。健康情報の2操作は既存の型を使い、運動7、食品5、食事9、栄養3操作の共用リクエストや個別の引数、汎用の戻り値を操作別の型に切り替える。

1. `ha-business` の `api.healthinfoapp.request` と `response` に操作別の型を置く。出典や一覧など応答内の構造も同じモジュールに置き、`ha-api` への依存を作らない。
2. `ha-api` の共通 Controller で要求の検証と成功応答の型を制約する。認証情報はパスとヘッダーで受け付ける。各操作の Service は `BaseAppApiService` の `checkRequest(request)` で利用判定を行う。必要な操作では `validateInput` で許可後に本文・クエリを検証し、`execute(request, response)` で Controller が用意した応答に業務結果を設定する。
3. 依存方向、操作ごとの型、公開項目とエラーを設計テストと OpenAPI 契約テストで確認する。共有モジュールの利用先を含めて [Java の品質検証](../../../verification.md) を実行する。

公開契約・DB・インフラを変更しないため移行作業は不要。切り戻す場合は両モジュールの入出力型と利用側を同時に戻す。
