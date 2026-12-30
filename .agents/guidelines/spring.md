# Spring の実装

## 基本方針

- [親 POM](../../ha-pom/pom.xml) の Spring Boot BOM、AWS BOM、個別の管理指定を実効 POM と照合する。Spring Framework・Security・Batch の API は Boot が解決した各版を基準とし、契約テストの JSON・YAML は既存の Jackson 3 の型に揃える。
- DIはコンストラクタインジェクションを使用する。
- DI対象のフィールドは原則として `private final` とし、ローワーキャメルケースで命名する。
- 本規約に反しない範囲で、既存の Controller、Service、Mapper/Repository、DTO 等の命名・例外処理を踏襲する。
- ビジネスロジックは `ha-business` に集約し、各アプリケーションモジュールに重複して実装しない。
- モジュール間および機能間の循環依存を禁止する。

## パッケージ構成

- `ha-api`、`ha-dashboard`、`ha-root-api` および `ha-business` は、原則として機能単位（Package by Feature）でパッケージを分割し、その配下を責務単位で分割する。
- 同一機能のパッケージ名はモジュール間で統一する。
- パッケージ名は小文字とする。
- `${機能名}` は `user`、`healthinfo` などの機能を表すパッケージ名とする。
- `ha-root-api` の各機能は `contents` 配下に配置する。
- CRUD用Serviceは機能単位で分割せず、`jp.co.ha.business.db.crud` に集約する。
- `ha-db` の責務別パッケージは [DB 規約](database.md) を参照する。
- モジュール全体に関係する設定、セキュリティ、共通例外処理などは、各モジュールのルートパッケージ配下に責務単位で配置する。
- 使用するクラスが存在しないパッケージは作成しない。

| モジュール | クラスの責務 | パッケージ |
| --- | --- | --- |
| ha-api | Controller | `jp.co.ha.api.${機能名}.controller` |
| ha-api | モジュール固有Service | `jp.co.ha.api.${機能名}.service` |
| ha-dashboard | Controller | `jp.co.ha.dashboard.${機能名}.controller` |
| ha-dashboard | モジュール固有Service | `jp.co.ha.dashboard.${機能名}.service` |
| ha-root-api | Controller | `jp.co.ha.root.contents.${機能名}.controller` |
| ha-root-api | モジュール固有Service | `jp.co.ha.root.contents.${機能名}.service` |
| ha-business | 機能用Service | `jp.co.ha.business.${機能名}.service` |
| ha-business | CRUD用Service | `jp.co.ha.business.db.crud` |

- 各機能のDTO、Validator、Calculatorなどは、必要に応じて当該機能の配下に `dto`、`validator`、`calculator` などの責務別パッケージを設ける。
- `src/test/java` 配下のパッケージ構成は、対応する `src/main/java` 配下のパッケージ構成と一致させる。

## クラスの呼び出し順序

業務機能の呼び出し順序は、以下を原則とする。

```text
Controller（ha-api / ha-dashboard / ha-root-api）
  → モジュール固有Service（Controllerと同一モジュール）
    → 機能用Service（ha-business）
      → CRUD用Service（ha-business、必要な場合のみ）
        → Mapper（ha-db）
```

- モジュール固有の処理が存在しない場合でも、Controllerと機能用Serviceの間には必ずモジュール固有Serviceを配置する。
- Controllerから `ha-business` のServiceを直接呼び出さない。
- Controllerおよびモジュール固有ServiceからCRUD用ServiceやMapperを直接呼び出さない。
- CRUD用Serviceが不要な場合は、機能用ServiceからMapperを直接呼び出してよい。
- DBアクセスが不要な機能では、CRUD用ServiceおよびMapperの呼び出しは不要とする。

## コントローラクラス

- HTTPリクエストの受付、入力形式の検証、モジュール固有Serviceの呼び出しおよびレスポンスの返却を担当する。
- ビジネスロジックは直接埋め込まない。

## サービスクラス

- 原則として上表のパッケージに `XxxService` という具象クラスを置き、呼び出し元から直接注入する。Spring 管理対象には `@Service` を付け、コンストラクタで依存を受け取り原則 `private final` のフィールドに保持する。
- 単一実装に対し、機械的にインターフェース、ServiceImpl、`.impl` パッケージを作成しない。将来の拡張の可能性、モック、DI、トランザクションだけを抽象化の理由にしない。
- 既存クラスで責務を満たせる場合は、不要なServiceクラスを新規作成しない。

### インターフェースを作成する条件

- 実装が複数ある、環境・設定や戦略で選択する、外部依存を分離する、モジュール間の公開契約を独立に管理する、フレームワークが要求するなど、具体的な理由を設計とテストに残す。
- 呼び出し元は原則としてその契約に依存し、実装は契約のパッケージ配下の `.impl` に置く。例として `FileStorageService` の実装は `S3FileStorageService` と `LocalFileStorageService` のように役割で区別し、安易に Impl を付けない。
- 共通モジュール・外部の契約をアプリ固有の型で実装する場合や、登録・照会で共通の処理手順を定義する場合は、依存方向と Controller との対応を優先して各機能の `service` に置く。

### Spring AOP に関する注意事項

- `@Transactional` 等を適用するクラスとメソッドにはクラスベースのプロキシを妨げる `final` を付けない。移動や改名時は Bean 名、修飾子、ポイントカットと注入先を確認する。

### モジュール固有Service（ha-api / ha-dashboard / ha-root-api）

- 各モジュール固有の入出力処理を担当する。
- リクエストデータの変換、レスポンスや画面表示用データの生成、日付・数値などの表示形式の変換を行う。
- `ha-business` の機能用Serviceを呼び出す。
- 固有処理が存在しない場合は、機能用Serviceへの単純な処理委譲を許可する。
- ビジネスロジックや業務上のトランザクション境界を定義しない。

### 機能用Service（ha-business）

- 機能単位のビジネスロジック、業務処理の実行順序、業務上の入力値チェック、認可およびデータ整合性を管理する。
- 複数の Mapper を使う場合も、業務処理の実行順序とトランザクション境界を管理する。
- 必要に応じてCRUD用Service、Mapper、Calculator、Validatorなどを呼び出す。
- 特定のアプリケーションモジュールやHTTP、JSON、画面表示形式に依存しない。
- 日付や数値は適切なデータ型で扱い、表示目的の文字列変換は行わない。
- 独立性の高い計算処理や業務チェックは必要に応じて別クラスに分離し、Serviceの肥大化を防止する。

### CRUD用Service（ha-business）

- 複数の機能用Serviceから再利用される共通データ操作を管理する。
- `ha-db` のMapperを利用してDB操作を行う。
- 共通化する必要がない場合は新規作成しない。
- create、read、update、delete別のサブパッケージを新設しない。
- 機能用Serviceや各アプリケーションモジュールへの逆方向の依存を禁止する。

## DBアクセス（ha-db）

- Mapper による SQL の実行とマッピングを担当する。
- ビジネスロジックを実装しない。
- `ha-business` や各アプリケーションモジュールに依存しない。

## トランザクションと設計検査

- 複数更新の原子性は機能用Serviceで保証する。既存の `UserWriteTransaction`、回復処理のロック、BatchのStep・チャンクの境界を確認する。自己呼び出しで新しいトランザクションが開始される前提を置かない。
- SQL単位の読取専用設定やロールバック条件を変更するときは、既存トランザクションへの参加、キャッシュの反映時点、外部送信の順序も検証する。
- 各モジュールの `*ArchitectureTest` が本番クラスの配置・依存を検証する。新しい機能は同じパッケージの本体とテストを対応させる。業務処理のない画面等で例外が必要な場合は、対象と理由をテストに明示する。実行手順は[品質検証](../../ha-docs/verification.md)を参照する。

## ソースコード探索方針

- 機能の追加・修正時は、対象モジュールおよび `ha-business` の対象機能パッケージを優先して確認する。
- DB操作が必要な場合は、`jp.co.ha.business.db.crud` および `ha-db` の関連クラス・SQLを確認する。
- 対応するテストクラスと既存の共通処理を確認し、重複実装を防止する。
- 作業に関係しない機能の探索は必要最小限とする。
