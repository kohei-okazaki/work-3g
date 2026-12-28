# #1371 解析の実装計画

[受入条件](./spec.md) ・ [作業記録](./tasks.md)

1. [既存の Excel 出力](../../../../ha-common/src/main/java/jp/co/ha/common/io/file/excel/builder/BaseExcelBuilder.java)と[親 POM](../../../../ha-pom/pom.xml)を確認する。読込側は同じ Apache POI 6.0.0 でシートの XML を順に読み、ふりがなや表示書式の影響を避ける。依存と出力処理は変更しない。
2. ha-batch の nutrition パッケージで版の定義、Excel 読込、食品行の変換を分ける。入力は取得済みストリームと版 ID。失敗時は入力値を出さず、成功時だけ既存の FoodChunk と公開照合用の FoodImportCheck を返す。副作用は入力の読込と解放に限定する。
3. 縮小した合成ブックとテスト専用の承認情報で境界と異常系を確認する。原本は手動指定で別途検算し、ヒープ使用量を測定する。ha-batch と依存モジュールの標準検証、要件・設計とリンクの確認を行う。
