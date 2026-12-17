# 書き込み条件の調査と移行

[変更前の調査](../../../../ha-db/baseline-1345.md) を基に、[Mapper XML](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/) の UPDATE 69件・DELETE 37件と [Java 側の Mapper](../../../../ha-db/src/main/java/jp/co/ha/db/mapper/) を照合した。

| 変更前の経路 | 条件と判断 |
| --- | --- |
| 16表 × Example 書き込み3種 | null や有効な Criteria がない場合に WHERE が消える。updateByExample は16件すべて未使用。updateByExampleSelective の13件と deleteByExample の15件も未使用。利用中の4件を移してから全48件と更新専用フラグメント16件を廃止する。 |
| 16表 × 主キー操作3種 | 主キーの等値条件が固定された部分更新・全列更新・削除を維持する。 |
| AccountRecoveryMapper の4件 | 利用者・世代・論理削除、トークン・所有者・未消費・期限、ダイジェスト、期限切れの各条件を維持する。 |
| RecoveryMailMapper の6件 | 要求ID、状態、期限など用途別の固定条件を維持する。試行回数の INSERT もキー重複時の加算に限定される。 |
| DataPurgeMapper の DeleteProvider 1件 | USER と API_LOG に限定し、論理削除済みかつ更新日時が上限以下の行を削除する。 |

1. [健康情報編集](../../03_design/05_rootapi/設計書_5.5.2.健康情報編集API.md)、[お知らせ削除](../../03_design/05_rootapi/設計書_5.6.4.お知らせ情報削除API.md)、[管理者編集](../../03_design/05_rootapi/設計書_5.2.2.管理者サイトユーザ編集API.md) の更新は既存の updateByPrimaryKeySelective に切り替える。主キーのみの場合も SET 句が空にならないよう、従来と同じ ID を維持する。健康情報の事前の所有者確認も維持する。
2. 管理者の権限明細は RootUserRoleDetailMtMapper.deleteByRoleManagementId で対象を固定する。権限再登録とログイン情報更新のトランザクション境界は維持する。
3. Java・XML・Batch の queryId などに旧 SQL への参照が残らないことを確認する。全件操作専用の追加要件はない。データ移行は不要。切り戻しは ha-db と ha-business を同時に行う。
