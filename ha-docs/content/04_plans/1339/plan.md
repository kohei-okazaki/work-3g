# ページング調査と変更方針

## 参照調査

基点は `1595f9d46`。[#1335 の調査](../1335/plan.md) で selectByExampleWithRowbounds は16表すべてから宣言と SQL が削除済みだった。大文字小文字を区別せずリポジトリを検索した結果、残るアプリケーション側の参照は [SelectOption](../../../../ha-common/src/main/java/jp/co/ha/common/db/SelectOption.java) の変換メソッドと [DatabaseSupportTest](../../../../ha-common/src/test/java/jp/co/ha/common/db/DatabaseSupportTest.java) のみ。変換時の int キャストを含めて削除する。規約、過去の計測資料、MyBatis 内部は維持する。

## ページ指定のある SELECT 全12件

[Mapper XML](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/) のオフセット付き LIMIT を調べ、業務サービス、画面、管理 API と Batch Reader を照合した。

| Mapper とメソッド | 利用箇所 | 順序 |
| --- | --- | --- |
| ApiLogMapper.selectByExample | 管理 API 通信ログ | ログ ID 降順 |
| HealthInfoMapper.selectByExample | [健康情報照会](../../03_design/01_dashboard/設計書_1.2.健康情報照会機能.md) | 作成日時・健康情報 ID の降順 |
| NewsInfoMapper.selectByExample | Dashboard・管理 API お知らせ | お知らせ ID 降順 |
| RootUserNoteInfoMapper.selectByExample | 管理 API メモ | メモ ID 降順 |
| CompositeHealthInfoMapper.selectAll | 管理 API 健康情報 | 健康情報 ID 降順 |
| CompositeInquriyMapper.selectAll | [問い合わせ一覧](../../03_design/05_rootapi/設計書_5.10.1.問い合わせ情報一覧取得API.md) | 登録日時・問い合わせ ID の昇順 |
| CompositeUserMapper.selectAll | 管理 API アカウント | ユーザ ID 降順 |
| CustomJobMapper.selectPageable | [実行履歴](../../03_design/05_rootapi/設計書_5.11.バッチ実行履歴一覧取得API.md) | 開始日時降順、インスタンス ID・実行 ID 昇順。結合後は引数名でも整列 |
| ApiLogMapper.selectByRegDate | DailyApiLogReader | 登録日時・通信ログ ID の昇順 |
| HealthInfoMapper.selectByHealthInfoRegDate | DailyHealthInfoReader、HealthInfoMigrateReader、MonthlyHealthInfoSummaryReader | 健康情報 ID 昇順 |
| CompositeUserMapper.selectAnalysisTarget | DailyUserReader | ユーザ ID・目標 ID の昇順 |
| CustomJobMapper.selectByCreateTime | DailyBatchLogReader | インスタンス ID・実行 ID の昇順 |

## 条件と境界

- [ExampleSql](../../../../ha-db/src/main/java/jp/co/ha/db/entity/ExampleSql.java) で列名と方向を検証する。ページ指定時に主キーがなければ最後のソート方向で主キーを追加する。順序指定がなければ主キー昇順。同じ主キーを重ねない。Pageable と単独の limit が両方ある場合は Pageable を優先する。
- [MyBatis-Spring の Reader](https://mybatis.org/spring/batch.html) はページ番号・件数・開始位置を渡す。4.1.0 では int の積を使うため、[BatchPaging](../../../../ha-db/src/main/java/jp/co/ha/db/BatchPaging.java) で開始位置と件数を検証し、ページ番号がある場合は long で積を照合する。Mapper を直接呼ぶ場合はページ番号を要求しない。
- 管理 API 5.11 は結合行への LIMIT で同一実行の引数が分断されていた。BATCH_JOB_EXECUTION の総件数を維持し、実行履歴のページを決めてから引数を取得する。別実行が同じインスタンスに属する場合、別ページにも同じインスタンス ID が現れ得る。
- 切り戻し時は共通オプション、SQL 生成処理、XML、集約処理を同時に戻す。DB 移行は不要。
