# 一般 API のリクエストとレスポンスの型

[#1411](https://github.com/kohei-okazaki/work-3g/issues/1411) の共通検証を維持し、健康情報の登録・照会と同じ配置で操作ごとの入出力を定義する。対象は [一般 API](../../03_design/02_api/openapi.yaml) の業務26操作。Actuator、他アプリの API、DB と公開仕様は対象外とする。

## 受入条件

- AC-01　各操作の専用 Controller が専用の Request と Response を型引数にして共通基底クラスを直接継承する。同名の API Service と 1 対 1 で対応させる。全 API Service が同じ操作の要求型と応答型を指定して `BaseAppApiService` を実装する。入力制約を評価し、エラーに API キーの値を含めない。
- AC-02　各業務操作が専用の Request と Response を使用する。両者を `ha-business` の `api.healthinfoapp` 配下に置き、結果区分だけを返す操作も区別する。
- AC-03　[運動](../../03_design/00_共通仕様/運動記録APIの共通仕様.md)と[食品・食事・栄養](../../03_design/00_共通仕様/食品と栄養管理APIの共通仕様.md)は権限確認後に本文を変換する。正常時と異常時の HTTP ステータス、JSON、通知と認証情報の保護を維持する。
