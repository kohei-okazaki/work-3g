# MyBatis の設定調査と移行判断（Issue #1342）

## 設定の読み込み経路

[共通設定](../../../../ha-common/src/main/resources/common.yml) は4アプリの application-local.yml と application-dev.yml から spring.config.import で読み込まれる。プロファイル別の common-local.yml、common-dev.yml も含め、MyBatis の独自設定はない。共通の上書きが必要になった場合は common.yml に置く。

| アプリ | DbConfig の取り込み元 | local・dev 共通の方針 |
| --- | --- | --- |
| ha-api | ApiConfig | Starter による自動構成 |
| ha-dashboard | DashboardConfig | Starter による自動構成 |
| ha-root | RootConfig | Starter による自動構成 |
| ha-batch | BatchConfig | Reader でも同じ SqlSessionFactory を使用 |

## 移行判断

| 変更前の項目 | 判断と根拠 |
| --- | --- |
| DbConfig の @PropertySource | 参照先の mybatis.properties とともに削除。ほかの設定を読み込んでいない |
| mybatis.config-location | 参照先の mybatis-config.xml とともに削除。YAML に configuration や config-location を追加しない |
| BIGINT の型エイリアス | XML での唯一の独自設定。Java 型名としての利用はなく、参照していたのは従来の DbConfigTest のみ |
| jdbcType が BIGINT の指定 | [Mapper XML](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/) 19件中の全74箇所を維持。Java の Long と JDBC の BIGINT は標準の LongTypeHandler で変換する |
| mapper-locations | 変更前も明示指定なし。@MapperScan と同一クラスパス上の同名 XML の自動読み込みを維持する |
| 自動マッピング | map-underscore-to-camel-case は既定値の false を維持。24件の resultMap および既存の SQL と列名は変更しない |

[DbConfig](../../../../ha-db/src/main/java/jp/co/ha/db/config/DbConfig.java) の MapperScan、キャッシュ構成、DB 共通 AOP、利用者登録用トランザクションは維持する。DB 移行、API 変更、環境変数の追加は不要。切り戻す場合は旧設定2ファイルと読み込み指定を一緒に復元する。

## 参照資料

- [MyBatis Spring Boot Starter の自動構成](https://mybatis.org/spring-boot-starter/mybatis-spring-boot-autoconfigure/)
- [MyBatis の型変換とマッピング](https://mybatis.org/mybatis-3/configuration.html)
- [MyBatis-Spring の Mapper XML 自動読み込み](https://mybatis.org/spring/mappers.html)
- [Spring Boot の外部設定](https://docs.spring.io/spring-boot/reference/features/external-config.html)
