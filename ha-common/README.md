# ha-common

## 概要
健康管理アプリの共通ロジックを管理するプロジェクト

共通設定を読み込む Spring Boot アプリケーションでは、親 POM の `spring-boot-starter-aspectj` を使い、`AopAutoConfiguration` がクラスベースの AOP プロキシを構成する。

## 外部 API のクエリ生成

`BaseApi` は GET のリクエストクラスが宣言するフィールドを対象に、`@JsonProperty` の値をクエリ名とし、getter で読み取った値を送信する。`BaseEnum` は `getValue()` のコード値を使用し、その他の値は `toString()` で文字列化する。値が `null` の項目は省略し、空文字は `name=` として送信する。

DTO にはエンコード前の値を設定する。クエリ名と値を UTF-8 でエンコードし、`UriComponentsBuilder` で既存のクエリに追加する。接続先 URL に含まれるエンコード済みのパスやクエリは既存のエスケープを使う。

## 依存関係
以下のJavaプロジェクトからの呼び出しを許容
- ha-api
- ha-batch
- ha-business
- ha-dashboard
- ha-db
- ha-root
