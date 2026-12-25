# 仕様書と設計書

- [要件トレーサビリティ](content/01_requirements/要件トレーサビリティ.md)から対象機能を絞り、[要件定義](content/01_requirements/README.md)、[基本設計](content/02_basic-design/README.md)、[詳細設計](content/03_design/機能一覧.md)の該当箇所を実装・テストと照合する。
- 機能追加・仕様変更では影響する各資料を更新し、要件IDから設計・実装・テストを追えるよう追跡表を保つ。
- API 仕様変更時は詳細設計内の該当する OpenAPI 定義も更新する。
  [一般 API](content/03_design/02_api/openapi.yaml)・[計算 API](content/03_design/04_calcapi/openapi.yaml)・[管理 API](content/03_design/05_rootapi/openapi.yaml)・[連携 API](content/03_design/06_trackapi/openapi.yaml)
- 仕様策定や実装計画には [specification-driven](../.agents/skills/specification-driven/SKILL.md) を使う。
- 文言だけの修正は関連箇所の整合性、リンク、必要な表示を確認し、実装規約やソース検証手順は読み込まない。テストが参照する OpenAPI 等の契約変更はルートの品質検証対象とする。
- 実装に影響する場合は対象モジュールの指示と関連する実装規約も確認する。仕様の変わらないリファクタリングや軽微な修正で不要な設計書を追加・変更しない。

## HA Docs への掲載

- [掲載可否とカテゴリの管理](README.md#掲載可否とカテゴリの管理)を確認する。要件・基本設計・詳細設計配下の通常の Markdown は自動掲載される。計画・運用手順は原本単位で確認し、非掲載の資料、認証情報、個人・健康情報、内部用の証跡を配信物に含めない。`navigation: false` と `search: false` でも本文は配信される。
- [Markdown の追加手順](README.md#markdown-を追加するとき)に従い、原本に H1、見出し、相対リンク、必要な Frontmatter を記す。通常の記事では Vue ページやメニュー定義に本文を複製しない。図は Mermaid のコードフェンスで書き、安全設定はサイト側で管理する。
- 掲載範囲、パス、検索・表示設定を変えた場合は[検証手順](README.md#build-setup)に従い、単体テスト、静的生成、生成物テストを行う。対象外の本文がダンプや検索データに含まれないこと、対象の記事が静的配信でも直接開けることを確認する。
