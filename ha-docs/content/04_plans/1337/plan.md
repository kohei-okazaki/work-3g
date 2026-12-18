# 検索条件の利用状況と移行結果（Issue #1337）

## 全16テーブルの確認

用途別 Mapper 移行直前の `0e116764e` を基準に、各 Example の `public Criteria and…` の宣言と、該当型を利用する ha-business・ha-api・ha-dashboard・ha-root・ha-batch の本番コードを照合した。使用数はクラスごとのメソッド数で、同一メソッドの複数回呼び出しは1件とする。実際の呼び出しは ha-business の検索サービスに集約されていた。[呼び出し元と移行先のメソッド一覧](../1338/plan.md)

| 移行前の型 | 行数 | 条件メソッド | 使用数 | 用途・検索条件 |
| --- | ---: | ---: | ---: | --- |
| ApiLogExample | 2,727 | 168 | 2 | 一覧、ログ ID 指定または総件数 |
| BmiRangeMtExample | 1,605 | 86 | 1 | 有効な BMI 範囲をキャッシュに取得 |
| HealthInfoExample | 2,238 | 132 | 5 | 健康情報 ID、利用者 ID、登録日時の BETWEEN、前回の ID 上限（未満）、最新1件、管理者一覧 |
| HealthInfoFileSettingExample | 1,575 | 84 | 0 | 利用なし。ユーザ ID による主キー検索・登録・全列更新 |
| InquiryManagementExample | 2,178 | 128 | 3 | 問い合わせ ID、状態の IN、管理者一覧 |
| InquiryStatusMtExample | 1,299 | 64 | 1 | 有効な問い合わせ状態を指定順に取得 |
| InquiryTypeMtExample | 1,819 | 102 | 1 | 有効な問い合わせ種別を指定順に取得 |
| NewsInfoExample | 1,272 | 62 | 2 | お知らせ ID、一覧、件数 |
| RootLoginInfoExample | 1,805 | 100 | 2 | 管理者 ID による検索 |
| RootRoleMtExample | 1,466 | 76 | 1 | 有効な権限をキャッシュに取得 |
| RootUserNoteInfoExample | 1,634 | 88 | 3 | メモ ID、ログイン ID 別の一覧・件数 |
| RootUserRoleDetailMtExample | 1,266 | 60 | 0 | 利用なし。権限管理 ID による削除と明細登録 |
| RootUserRoleMngMtExample | 926 | 36 | 0 | 利用なし。権限管理の登録 |
| UserExample | 2,340 | 140 | 4 | ユーザ ID、暗号化メール、パスワード期限（当日を含む）、管理者一覧 |
| UserHealthGoalExample | 1,409 | 72 | 2 | ユーザ ID に一致する有効な目標を1件取得 |
| UserRecoveryTokenExample | 1,609 | 86 | 4 | ユーザ ID、トークン、発行日時の下限（超過） |
| 合計 | 27,168 | 1,484 | 31 | 13テーブルで使用、3テーブルは未使用 |

使用された31件はすべて用途別 SQL に移行し、未使用の1,453件とともに条件生成メソッドを廃止した。13テーブルすべてで未削除条件を適用する。結合一覧の3件は Example から並び順とページ条件のみを受け取っていた。

## 残した検索条件

- `GeneratedCriteria` は比較式の生成、`Criteria` はその継承、`Criterion` は式と値の保持を担っていた。任意の条件を OR でつなぐ呼び出しや distinct 指定はなかった。固定条件と AND は各 SQL に記述し、回復トークンの未消費判定は IS NULL、状態の複数指定は IN を使う。状態配列が null のときはサービスで全状態を数え、空配列は0件となる。
- [HealthInfoPeriodCondition](../../../../ha-db/src/main/java/jp/co/ha/db/condition/HealthInfoPeriodCondition.java) は登録期間と利用者 ID を一覧・件数で共有する。開始と終了は両端を含み、逆転した範囲は従来どおり0件。利用者の省略は一覧だけで許す。件数 SQL の利用者条件は常に固定する。
- [HealthInfoCountCondition](../../../../ha-db/src/main/java/jp/co/ha/db/condition/HealthInfoCountCondition.java) は件数取得の任意の2つの ID を保持する。両 ID が必須の本人詳細にこの条件を流用しない。単独の ID、状態リストなどは既存の引数で足りる。
- `BaseExample.limit` は健康情報の上限指定に [SelectOption](../../../../ha-common/src/main/java/jp/co/ha/common/db/SelectOption.java) を使い、最新1件は SQL に固定する。上限0は空結果。`pageable` は同じ SelectOption のページ条件を使い、開始位置と件数をバインドする。[SortColumns](../../../../ha-db/src/main/java/jp/co/ha/db/condition/SortColumns.java) は8テーブルの列・方向と同順位時の主キー順を検証する。
- `BaseExample.lock` は呼び出しも SQL からの参照もなかった。利用者・トークンのロックは FOR UPDATE、送信要求は FOR UPDATE SKIP LOCKED を個別の SQL に維持する。以上から Example と基底クラスの残存は0件。

## 適用前後の比較

[計測基準](../../../../ha-db/baseline-1345.md) と同じ ha-db/src の本体を対象とし、空行・コメントを含む物理行を集計した。Java の型数は class、interface、enum、record の宣言を含む。内部型には移行前の48クラスとパージ用 SqlProvider も含めた。XML は mybatis-config.xml を含み、DDL、テスト、設定用 properties、ビルド成果物は除外した。

| 指標 | #1345 基準 b871d3bad | #1338 直前 0e116764e | #1338 完了 a7b1da63b | #1337 完了 |
| --- | ---: | ---: | ---: | ---: |
| Java ファイル（トップレベル型） | 86 | 72 | 50 | 52 |
| class 宣言（内部含む） | 108 | 93 | 27 | 27 |
| 全型（内部含む） | 135 | 121 | 50 | 52 |
| Example と BaseExample | 17 | 17 | 0 | 0 |
| GeneratedCriteria・Criteria・Criterion | 48 | 48 | 0 | 0 |
| Java 行数 | 34,684 | 33,231 | 5,954 | 5,971 |
| XML 行数 | 4,881 | 1,810 | 1,432 | 1,432 |
| 本体合計行数 | 39,565 | 35,041 | 7,386 | 7,403 |
| sql 定義 / include 参照 | 51 / 152 | 29 / 39 | 0 / 0 | 0 / 0 |

#1338 で Example と SQL 断片を廃止済み。#1337 単独では条件用の record 2型を加え、Java は差し引き17行増加した。両 Issue を通算すると全型は69減、Java と XML の合計は27,638行減。生成由来の Example_Where_Clause、Update_By_Example_Where_Clause、Base_Column_List はいずれも0件で、手書きの共通断片も残っていない。
