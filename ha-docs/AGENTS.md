# 仕様書と設計書

- [要件定義](content/01_requirements/README.md)、[基本設計](content/02_basic-design/)、[詳細設計](content/03_design/) から対象機能に関係する箇所を照合する。
- API 仕様変更時は詳細設計内の該当する OpenAPI 定義も更新する。
  [一般 API](content/03_design/02_api/openapi.yaml)・[計算 API](content/03_design/04_calcapi/openapi.yaml)・[管理 API](content/03_design/05_rootapi/openapi.yaml)・[連携 API](content/03_design/06_trackapi/openapi.yaml)
- 仕様策定や実装計画には [specification-driven](../.agents/skills/specification-driven/SKILL.md) を使う。
- 文言だけの修正は関連箇所の整合性、リンク、必要な表示を確認し、実装規約やソース検証手順は読み込まない。テストが参照する OpenAPI 等の契約変更はルートの品質検証対象とする。
- 実装に影響する場合は対象モジュールの指示と関連する実装規約も確認する。仕様に影響しない軽微な実装修正で不要な設計書を追加・変更しない。
