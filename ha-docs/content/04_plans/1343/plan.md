# MyBatis の依存宣言とバージョン管理（Issue #1343）

## 親 POM の構成

[ha-pom](../../../../ha-pom/pom.xml) の dependencies に MyBatis Spring Boot Starter を宣言し、ha-common を含む子7モジュールが継承する。ha-db と ha-batch の POM は 8d149641e と同じである。

[Spring Boot の管理対象一覧](https://docs.spring.io/spring-boot/4.2/appendix/dependency-versions/coordinates.html) と 4.2.0 の BOM を確認した。MyBatis、MyBatis-Spring、Starter はいずれも対象外で、検証用コピーで3つのバージョン指定をすべて省くと Maven の validate が3件のバージョン未指定エラーで失敗した。

Spring Boot と AWS の BOM を維持し、MyBatis 関連では [Starter](https://mybatis.org/spring-boot-starter/mybatis-spring-boot-autoconfigure/) のバージョンだけを指定する。Starter が提供する本体と MyBatis-Spring を使用し、Spring Boot 関連は引き続き Spring Boot BOM で 4.2.0 を適用する。

| 依存 | 指定方法 | 8d149641e | 変更後 |
| --- | --- | --- | --- |
| org.mybatis:mybatis | Starter からの推移的依存 | 3.6.0 | 3.5.19 |
| org.mybatis:mybatis-spring | Starter からの推移的依存 | 4.1.0 | 4.1.0 |
| org.mybatis.spring.boot:mybatis-spring-boot-starter | 親 POM の直接依存 | 4.1.0 | 4.1.0 |
| org.mybatis.spring.boot:mybatis-spring-boot-autoconfigure | Starter からの推移的依存 | 4.1.0 | 4.1.0 |

## 利用箇所とスコープ

- ha-db は @Param と @MapperScan を、ha-batch は SqlSessionFactory と MyBatisPagingItemReader を直接使用する。4アプリの自動構成は Starter を使用する。
- ha-business と ha-root はテストで MybatisAutoConfiguration を参照し、ha-business は SQL の検証に MyBatis の API も使用する。ha-api、ha-dashboard、ha-common は直接 import しない。
- MyBatis 関連の4ライブラリは compile のまま維持する。Spring Boot Starter Test、H2、Testcontainers MySQL、Web MVC Test、Spring Security Test、JSON Schema Validator の6件は test のまま維持する。

## 依存ツリーの比較手順

変更前後の独立した作業ディレクトリで次を実行した。

~~~powershell
mvn -B -ntp -f ha-pom/pom.xml -P local dependency:tree "-Dverbose=true"
mvn -B -ntp -f ha-pom/pom.xml -P dev dependency:tree "-Dverbose=true"
~~~

Maven 3.9.11、Dependency Plugin 3.7.0 で親と子の全8件を比較した。両プロファイルで解決結果が一致し、変更前からの差は MyBatis 本体の 3.6.0 から 3.5.19 への切り替えのみ。Starter が要求していた 3.5.19 と直接指定していた 3.6.0 の競合は解消した。commons-io と org.jetbrains:annotations には既存のバージョン差があり、選択される 2.22.0 と 13.0 に変化はない。
