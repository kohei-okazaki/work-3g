# JVM ヒープ監視

[親 POM](../../../../ha-pom/pom.xml) で導入済みの Spring Boot Actuator が、アプリケーションごとに Micrometer の `MeterRegistry` と標準の計測処理を構成する。[CommonConfig](../../../../ha-common/src/main/java/jp/co/ha/common/config/CommonConfig.java) がサーブレット環境でのみレジストリーを [RequestInterceptor](../../../../ha-common/src/main/java/jp/co/ha/common/web/interceptor/RequestInterceptor.java) に渡す。監視用の HTTP 呼び出しや定期処理は追加しない。

## リクエストログの読み方

健康管理 API と管理 API では、動的リクエストの開始と終了に INFO で `Memory=1,024KB` の形式で記録する。これは計測時点の JVM 全体のヒープ使用量である。同時処理や GC の影響も受けるため、開始と終了の差から個々のリクエストの割り当て量は求められない。

- `jvm.memory.used` のうち `area=heap` の全プールをバイト単位で合計し、1,024 で割って端数を切り捨てる。既存ログに合わせて単位表記は KB とする。非ヒープ領域は含まない。
- 旧実装は `Runtime.totalMemory()` と `freeMemory()` をそれぞれ KB に切り捨ててから差を取っていた。切り捨ての順序、プールごとの取得時刻、GC の影響で値が異なる場合がある。
- ゲージがない、またはいずれかの値が負数・非有限の場合は `Memory=N/A` とする。集計時は欠測として扱い、有効な `Memory=0KB` と区別する。
- 初回の INFO 出力時にゲージの一覧を解決し、以後は値だけを読み直す。静的リソースと INFO 無効時は計測しない。Dashboard は従来どおり WARN、Batch は非 Web 起動とする。
- MDC の識別子で開始と終了を照合する。開始ログの `URI` は MVC のルートパターン（未取得時は `N/A`）とし、パス変数の実値、パラメータ、ヘッダーを記録しない。旧ログの `HEADER` や実 URL に依存した検索条件は見直す。

## 標準メトリクスと使用率

| メトリクス | 用途 |
| --- | --- |
| `jvm.memory.used` | プールごとの使用量。リクエストログで参照するのはこの値だけ。 |
| `jvm.memory.committed` | JVM が確保済みの容量。旧使用率に対応する分母。 |
| `jvm.memory.max` | プールの上限。上限未定義のプールもあるため単純合算して使用率の分母にはしない。 |
| `jvm.gc.pause` | GC 停止時間。対象イベントの発生後にタイマーが登録される。 |
| `jvm.threads.live` | 生存スレッド数。 |
| `process.cpu.usage`、`system.cpu.usage` | プロセスと実行環境の CPU 使用率。 |

旧 `SystemMemory.getMemoryUsageRate()` は KB 単位の使用量を確保済み容量で割り、百分率で小数第 1 位まで表示していた。本番の呼び出しがなく、使用率のログもないため廃止した。同じ観点で分析する場合は、両方とも `area=heap` に絞り、確保済み容量の合計が正のときに `100 × Σused / Σcommitted` を用いる。最大容量に対する余裕を示す指標とは区別する。

## 公開範囲と AWS 運用

[健康管理 API](../02_api/設計書_2.0.2.集約ヘルスチェックAPI.md) と [管理 API](../05_rootapi/設計書_5.0.2.集約ヘルスチェックAPI.md) は HTTP で health のみを公開し、詳細とコンポーネントを隠す。`/actuator/metrics`、`env`、`heapdump` は公開しない。Dashboard は管理用 HTTP を無効にする。[死活確認バッチ](../03_batch/設計書_3.1.ヘルスチェックバッチ.md) は従来どおり liveness を使用する。

[ECS 定義](../../../../ha-infra/terraform/01_applications/modules/ecs.tf) は Fargate の標準出力を `awslogs` で CloudWatch Logs に送り、Container Insights は無効にしている。[ECS の MemoryUtilization](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/available-metrics.html) はサービスのタスクが使用するメモリと予約量の比率で、JVM ヒープ以外の使用量も含む。

JVM の時系列監視を追加する場合は、Micrometer の CloudWatch レジストリーによる定期送信を検討できる。送信権限、間隔、プールなどのディメンションの組み合わせ、[CloudWatch 料金](https://aws.amazon.com/cloudwatch/pricing/)を事前に確認する。今回は既存ログを利用し、カスタムメトリクスの送信、ログフィルター、アラームは追加しない。

標準仕様は [Spring Boot のメトリクス自動構成](https://docs.spring.io/spring-boot/reference/actuator/metrics.html)、[管理エンドポイントの公開設定](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html)、[Micrometer の JVM 計測](https://docs.micrometer.io/micrometer/reference/reference/jvm.html) を参照する。
