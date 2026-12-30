# データベース

## DB構造・マイグレーション

- [実行時 Flyway と手動 Maven Plugin](../../ha-db/pom.xml) の版は別管理。MyBatis 本体は [親 POM の管理指定](../../ha-pom/pom.xml) を確認する。Compose・Testcontainers の MySQL タグと RDS のエンジン指定・パッチは[区別して照合する](../../ha-tools/docker/README.md)。
- DB 構造の正は [Flyway DDL](../../ha-db/src/main/resources/db/migration/) とする。対象機能から関連テーブルを特定し、適用順に列の型・NULL・既定値・主キー・制約を確認する。
- スキーマ変更には新しいマイグレーションを追加する。適用済みのファイルは原則変更しない。

## MyBatisの基本方針

- MyBatis Generator を再導入しない。呼び出し元から既存の型、Mapper、同名 XML、テストを追い、業務仕様に必要な操作だけを実装する。同一責務の Mapper やメソッドを重複させず、全テーブル一律の CRUD や将来用の汎用検索基盤を作らない。
- [親 POM](../../ha-pom/pom.xml) の MyBatis Spring Boot Starter と Spring Boot の自動構成を優先する。[DbConfig](../../ha-db/src/main/java/jp/co/ha/db/config/DbConfig.java) の `@MapperScan` を使い、セッションファクトリーやテンプレートを重複定義しない。共通の上書きが必要な場合だけ [common.yml](../../ha-common/src/main/resources/common.yml) に集約する。
- [Spring の呼び出し順序](spring.md#クラスの呼び出し順序) と [Service の責務](spring.md#サービスクラス) に従う。Mapper は SQL の実行とマッピングを担い、業務の実行順序やトランザクション境界を管理しない。Spring Batch の `queryId`、フレームワーク固有のアクセス、DB テストでの直接利用を通常の業務処理の迂回に使わない。

## Entity・DTO・Condition

[ha-db の Java パッケージ](../../ha-db/src/main/java/jp/co/ha/db/) は責務別に分ける。型を選ぶ前に、取得後の変更と書き戻しの有無を確認する。

| 用途 | 配置・判断 |
| --- | --- |
| テーブルの行 | `entity`。主キーは Entity に直接持たせ、単一主キーだけの Key クラスは原則作らない。不要な継承やテーブルにない検索結果項目を追加しない。登録・更新用は通常の class を優先する。 |
| 検索条件 | 固定条件は用途別 Mapper メソッドの引数と SQL で表す。複数の値をまとめる必要があるときだけ `condition` に専用型を置く。Example・GeneratedCriteria・Criteria を再作成しない。 |
| 取得専用の結果 | JOIN・集計・部分取得には必要に応じて `dto` を使う。単一の値で足りる場合は型を増やさない。API や画面表示専用の DTO は ha-db に置かない。 |

- 複合主キーや所有者確認に必要な識別子を省略しない。[CompositeHealthInfoKey](../../ha-db/src/main/java/jp/co/ha/db/condition/CompositeHealthInfoKey.java) は健康情報 ID とユーザ ID を組にする検索条件である。
- 不変の検索条件・取得専用 DTO には必要に応じて record を使う。結果を `<constructor>` で対応付ける際は引数の順序・型・外部結合時の NULL を確認する。
- [DataBaseCommonAspect](../../ha-db/src/main/java/jp/co/ha/db/aspect/DataBaseCommonAspect.java) の処理対象、暗号化・復号とログのマスキングを維持する。採番や `CompositeUser` の復号のように値を書き戻す型には必要な setter を残す。

## Entity・Mapperの命名規則

- テーブルの行を表す Entity は原則 1 テーブルに 1 クラスとする。物理名をパスカルケースに変換し、原則として `Entity` 接尾辞を付けない。同じ責務の Entity や Mapper を重複して作らない。
- テーブル別 Mapper は Entity 名に `Mapper` を付け、DI フィールドは原則その先頭を小文字にしたローワーキャメルケースとする。Mapper XML はインターフェースと同じクラスパス位置・同じ名前（拡張子を除く）とし、`namespace` にインターフェースの完全修飾名を指定する。
- 複数テーブルにまたがる処理は[配置基準](#mapperの責務配置基準)で責務を決める。Service、DTO、Condition、Controller、Form 等は業務上の責務や用途で命名し、物理名の変更だけを理由に改名しない。

| テーブル物理名 | Entity | Mapper | Mapper XML |
| --- | --- | --- | --- |
| `HEALTH_INFO` | HealthInfo | HealthInfoMapper | HealthInfoMapper.xml |
| `ROOT_LOGIN_INFO` | RootLoginInfo | RootLoginInfoMapper | RootLoginInfoMapper.xml |
| `USER_HEALTH_GOAL` | UserHealthGoal | UserHealthGoalMapper | UserHealthGoalMapper.xml |
| `DASHBOARD_USER_INFO` | DashboardUserInfo | DashboardUserInfoMapper | DashboardUserInfoMapper.xml |

物理名を変更するときは、適用済みの Flyway ファイルを変更せず、新規マイグレーションを追加する。対応する Entity・Mapper・XML も改名し、[影響調査](#既存機能の維持影響調査)を全モジュールで行う。テスト・テストデータ・設計書を更新し、既存データと外部インターフェースの維持、旧名の残存箇所と理由を確認する。

## Mapperの責務・配置基準

- [Mapper](../../ha-db/src/main/java/jp/co/ha/db/mapper/) は専用のものも `jp.co.ha.db.mapper` 直下に置く。[Mapper XML](../../ha-db/src/main/resources/jp/co/ha/db/mapper/) の SQL ID はメソッド名と一致させる。
- `custom`、`composite`、`join`、`union` 等で型や Mapper のサブパッケージを作らない。設定は `config`、Aspect や TypeHandler 等は実行基盤の責務に応じて配置する。
- SQL ごとに次の順で判断する。配置の都合で SQL を分割したり、JOIN・UNION・サブクエリ・CTE の有無だけで専用 Mapper を作ったりしない。

| 操作対象 | 配置先 |
| --- | --- |
| 単一テーブル | 検索・更新・削除・登録・集計・ページングをそのテーブルの Mapper にまとめる。複数表を扱う業務でも、各 SQL が単一表ならこの基準を使う。 |
| 複数テーブルで主テーブルが明確 | 取得目的と操作対象から主テーブルを決め、その Mapper に置く。例として健康情報と BMI 区分の結合は `HealthInfoMapper` が扱う。 |
| 特定の表に責務を置けない横断処理 | 既存の実装を確認し、独立した Mapper が必要な場合だけ理由をクラスの Javadoc に記載して作成する。フレームワーク管理表は標準機能を優先する。 |

## SQLの実装方針

- 原則として Mapper XML のステートメント内に必要な句を明記する。必要な列に絞って列名を明示し、`resultMap` は共有してよい。動的条件には MyBatis 標準の `<if>`、`<choose>`、`<where>`、`<set>`、`<foreach>` 等を使う。
- 可読性と追跡性のため、列や条件の重複は許容する。SQL 全体が同じなら既存メソッドを再利用できるか確認する。
- 列一覧や WHERE 句等を `<sql>` と `<include>` で共通化することは Mapper 間の参照も含め原則禁止する。例外は理由を明記して事前承認を得る。`<include>` の入れ子は禁止する。

### Mapper XML の共通書式

- すべてのステートメントと既存の SQL 断片に適用する。予約語、`TRUE`、`FALSE`、`NULL` は大文字にし、組み込み関数も原則大文字にする。テーブル名、列名、別名、文字列リテラルの大文字・小文字は変えない。
- 1 階層は半角スペース 2 文字とし、タブを使わない。主要な句は原則それぞれ独立した行に揃え、内容を 1 階層下げる。カンマは行末に置き、比較演算子の前後に半角スペースを入れる。不要な空行と行末スペースを除き、ステートメント間は 1 行空ける。

### 検索・結合・集計

- `SELECT` の取得項目は集計関数も含めて原則 1 行に 1 項目とし、`AS` と別名は対象の式と同じ行に置く。`FROM` は `SELECT` と同じ位置に揃え、次の行にテーブル名を書く。
- `WHERE`、`HAVING`、結合条件は原則 1 行に 1 条件とし、`AND` / `OR` を行頭に置く。`BETWEEN` 内の `AND` は同じ行に残す。括弧内は 1 階層下げ、条件の順序と括弧の構造を維持する。
- `INNER JOIN`、`LEFT OUTER JOIN` などは結合先ごとに改行し、`FROM` のテーブル名と揃える。`ON` と後続の結合条件は `JOIN` から 1 階層下げる。
- `GROUP BY`、`HAVING`、`ORDER BY`、`LIMIT` はそれぞれ改行する。グループ化と並び替えの対象は 1 行に 1 項目とし、`ASC` / `DESC` は対象列と同じ行に書く。`LIMIT` の開始位置・件数の指定方法と順序を維持する。
- サブクエリは外側の括弧から 1 階層下げ、内部にも同じ規約を適用する。`UNION` / `UNION ALL` は独立した行に置く。`CASE` と `END` を揃え、内側の `WHEN` と `THEN`、`ELSE` の対応をインデントで示す。評価順や結果を変えない。

### 登録・更新・削除

- `INSERT INTO テーブル名 (` と `VALUES (` の下に、登録列と対応する値を同じ順序で 1 行に 1 項目ずつ書く。採番方法と NULL の扱いを維持する。
- `UPDATE`、`SET`、`WHERE` はそれぞれ改行し、更新列と設定値を 1 組ずつ同じ行に書く。動的な部分更新の条件と代入順を維持する。
- `DELETE FROM` と `WHERE` は改行し、論理削除と物理削除の使い分けを変えない。更新・削除の `WHERE` にも検索と同じ書式を使う。

### MyBatis の動的 SQL

- `<if>`、`<choose>`、`<when>`、`<otherwise>`、`<where>`、`<set>`、`<trim>`、`<foreach>`、`<bind>`、`<sql>`、`<include>` は原則として開始・終了タグを別の行に置き、内側の SQL と子タグを 1 階層下げる。自己終了タグは 1 行でよい。
- `#{...}` と `${...}` の内部、バインド順、タグの分岐条件は変更しない。CDATA、XML エスケープ、SQL ヒントの意味を保つ。空白や改行が動的 SQL の区切りや接頭辞の除去に影響する場合は既存の動作を優先し、生成された `BoundSql` を確認する。

### 記述例

結合と動的な検索条件を含む例。条件を追加する `<if>` は `WHERE` の条件と同じ位置に置く。

```xml
<select id="findExecutions" resultMap="RecentExecutionResultMap">
  SELECT
    BJI.JOB_NAME,
    BJE.STATUS,
    BJE.START_TIME,
    BJE.END_TIME
  FROM
    BATCH_JOB_EXECUTION BJE
    INNER JOIN BATCH_JOB_INSTANCE BJI
      ON BJE.JOB_INSTANCE_ID = BJI.JOB_INSTANCE_ID
  WHERE
    BJE.START_TIME BETWEEN #{from} AND #{to}
    <if test="status != null">
      AND BJE.STATUS = #{status}
    </if>
  ORDER BY
    BJE.START_TIME DESC,
    BJE.JOB_EXECUTION_ID DESC
  LIMIT
    #{limit}
</select>
```

登録列と値、更新対象と条件、物理削除の例。実装時は対象テーブルの必須列、所有者条件、削除方式に従う。

```xml
<insert id="insert" useGeneratedKeys="true" keyProperty="workoutId">
  INSERT INTO WORKOUT (
    SEQ_USER_ID,
    WORKOUT_DATE,
    MEMO
  )
  VALUES (
    #{seqUserId},
    #{date},
    #{memo}
  )
</insert>

<update id="update">
  UPDATE
    WORKOUT
  SET
    WORKOUT_DATE = #{date},
    MEMO = #{memo},
    UPDATE_DATE = CURRENT_TIMESTAMP(6)
  WHERE
    SEQ_USER_ID = #{seqUserId}
    AND SEQ_WORKOUT_ID = #{workoutId}
    AND DELETE_FLAG = FALSE
</update>

<delete id="deleteByPrimaryKey">
  DELETE FROM
    NEWS_INFO
  WHERE
    SEQ_NEWS_INFO_ID = #{seqNewsInfoId,jdbcType=BIGINT}
</delete>
```

複雑な SQL の例は、[履歴のページを確定してから結合する `selectPageable`](../../ha-db/src/main/resources/jp/co/ha/db/mapper/BatchJobExecutionMapper.xml)、[空のリストを扱う `countActiveByStatuses`](../../ha-db/src/main/resources/jp/co/ha/db/mapper/InquiryManagementMapper.xml)、[`CASE` と `<trim>` を組み合わせる `advanceAuthenticationVersion`](../../ha-db/src/main/resources/jp/co/ha/db/mapper/DashboardUserInfoMapper.xml) を参照する。

## SQLの安全性・ページング

- 値は原則 `#{...}` でバインドし、外部入力を `${...}` で直接展開しない。識別子や方向は固定 SQL か許可リストで決める。動的な ORDER BY は [SortColumns](../../ha-db/src/main/java/jp/co/ha/db/condition/SortColumns.java) でテーブル別の列名と方向を検証し、検証済みの式だけを使う。
- UPDATE・DELETE では対象を限定する条件を必須にする。null・空条件・空の IN リストで条件が消える場合は実行を拒否するか、対象が必ず 0 件になる SQL にする。業務上正当な全件操作は専用メソッドに分離する。
- 論理削除・所有者・認証認可・期限・排他の条件を維持する。結合先の条件を移すときは、対応行がない場合にも主データを残すか確認する。
- ページングは DB 側で行い、RowBounds を使わない。件数とオフセットはバインドし、同順位でも順序を一意にする。件数 SQL と一覧の単位を揃え、履歴単位の一覧ではページ内の履歴を確定してから複数の明細を結合する。
- DB の採番方式を維持する。登録後に採番値を使い、JDBC で取得できる場合は `useGeneratedKeys="true"` と `keyProperty` を優先する。登録件数と Entity に書き戻す主キーを区別する。

## 既存機能の維持・影響調査

- Mapperの移動、統合、廃止、SQLフラグメントの展開に伴い、正常な業務仕様、API仕様およびSQLの実行結果・副作用を維持する。明示されたセキュリティ対策による不正操作の拒否はこの限りではない。
- NULL、DBのデフォルト値、論理削除、所有者確認、検索条件、UNIONとUNION ALLの重複行の扱い、ソート順およびページング仕様を維持する。
- トランザクション境界、行ロック、原子性、排他制御、キャッシュ、暗号化・復号、ログマスキングおよびパフォーマンスへの影響を確認する。
- 削除・移動前には全利用モジュールのimport等の直接参照に加え、Mapper XMLのnamespace、SQL ID、resultMap、parameterType、resultType、TypeAlias、MapperScan、ComponentScan、AOPのポイントカット、Spring BatchのqueryId、OGNL、リフレクション、設定ファイルおよび関連テストを確認する。
- Javaソース上の直接参照がないという理由だけでクラス、メソッド、SQL、getter・setter、アノテーション等を削除しない。

## テスト・品質検証

- Mapper・XML・マッピング変更時は対応する JUnit を追加・修正する。正常系・異常系・境界値について、実際の XML から組み立てた BoundSql の条件、バインド順と値、結果型・列対応を検証する。
- 空条件で更新・削除されないこと、別の所有者や論理削除済みの行を対象にしないことを確認する。変更に応じて期限、ロック、採番値、同順位とページ境界、結合による重複・欠落も検証する。
- SQL の実行結果・副作用や DB 固有の挙動は Testcontainers の専用 MySQL に Flyway を適用し、架空のテストデータで検証する。本番・開発 DB とは分離し、開発用 Compose と MySQL の版とテーブル構成を揃える。テーブル不足を理由に DB 検証をモックへ置き換えない。Service 単体の依存先はモックでよい。
- [共通の品質基準](../../AGENTS.md#設計と品質) と JaCoCo の下限を維持する。実行範囲は [code-change-verification](../skills/code-change-verification/SKILL.md)、追加の結合テストと計測方法は [ha-db の検証手順](../../ha-db/coverage.md) に従う。
