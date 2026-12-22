# dev の HTTPS 移行方針と受入条件

[親 Issue #1293](https://github.com/kohei-okazaki/work-3g/issues/1293) のうち、[No.1 #1380](https://github.com/kohei-okazaki/work-3g/issues/1380) では通信経路の調査と設計までを行う。[移行計画](plan.md) に現行値と後続の設定名、[作業・検証一覧](tasks.md) に担当と実機確認をまとめた。[No.2 #1381](https://github.com/kohei-okazaki/work-3g/issues/1381) では AC-01 の証明書準備と DNS 検証を実装。[No.3 #1382](https://github.com/kohei-okazaki/work-3g/issues/1382) では [共有 ALB と ECS の接続](../../../../ha-infra/terraform/01_applications/modules/public_alb.tf)、タスクへの直接受信廃止、ALB と公開 Alias の切り替えを実装。[No.4 #1383](https://github.com/kohei-okazaki/work-3g/issues/1383) で [CloudFront と専用 S3](../../../../ha-infra/terraform/01_applications/modules/root_front.tf) を定義した。[No.5 #1384](https://github.com/kohei-okazaki/work-3g/issues/1384) では Dashboard と一般 API で、ALB 経由の HTTPS と内部 HTTP の判定、HSTS、監視経路を実装した。AWS 反映と公開入口の切替は未実施。

## 守る境界

- dev の外部経路でログイン情報、Cookie、API キー、健康情報、再設定用トークンを平文で送らない。外部公開は必要なホストだけに絞り、停止中も ECS の直接受信と S3 の匿名読み取りを許さない。
- [管理画面の要件](../../01_requirements/05_root/要件定義書.md)に従い、管理画面と管理 API は同一サイト内の別 HTTPS オリジンとする。画面の静的ファイルを取得できても管理操作には接続元制限、セッション認証、操作権限、CSRF 検証が必要。
- [要件トレーサビリティ](../../01_requirements/要件トレーサビリティ.md)の SYS-NFR-002・004・006・008 と[実行環境と運用](../../02_basic-design/09_infrastructure/実行環境と運用.md)を基準とする。[現行の非機能要件](../../01_requirements/00_system/非機能要件.md)は HTTPS 終端を Terraform 管理外としている。No.10 で実装結果に合わせて更新する。SYS-NFR-004 の実装済み表記から実環境の HTTPS 配備は判断できない。
- SYS-NFR-006 と [Track の要件](../../01_requirements/06_trackapi/要件定義書.md)には独自認証の記述に差がある。[登録 API](../../03_design/06_trackapi/openapi.yaml) の署名検証は維持する。署名不要の疎通確認も dev では外部に出さない。

## 受入条件

| ID | 後続で確認する結果 | 担当 No. |
| --- | --- | --- |
| AC-01 | ゾーンとドメイン未設定の初期状態で公開資源を作らない。設定後は既存公開ゾーンを使い、各証明書の名前とリージョンが一致する。ALB 停止後も検証 CNAME が残る。 | 2、3、4 |
| AC-02 | dev の ALB は最大 1 台。既知ホストだけ HTTPS へ転送し、未知 Host・許可外の送信元・未公開 API は拒否する。全タスクの公開 IP ではアプリに接続できない。 | 3、9 |
| AC-03 | 管理画面は CloudFront で直リンク・再読込ができ、欠落アセットはエラーになる。S3 の匿名取得と旧 Website 経由の取得はできない。 | 4、8 |
| AC-04 | Dashboard の遷移とメールのリンクは正規の HTTPS。管理画面は許可オリジンからのみ資格情報付きで利用可能。CSRF 不一致・失効済みセッションは拒否し、転送偽装やリダイレクトループがない。 | 5、6 |
| AC-05 | local の既存 HTTP とポート、内部の登録・監視・署名検証は ALB に依存しない。RDS は非公開・保存時暗号化を保ち、接続ごとに TLS を確認できる。 | 3、5、6、7 |
| AC-06 | 新規・更新・停止・再開でデータ、配布済みイメージ、希望数を意図せず変えない。ALB 停止時は管理画面の静的配信が残り、管理 API は利用できない。配布失敗時に旧版へ安全に戻せる。 | 3、4、8、9 |
| AC-07 | 検証結果を実機とモックに分け、未実施事項、費用、切り戻し条件、外部管理者の手順を追跡できる。 | 9、10 |

## 対象外と残るリスク

公開サブネットと送信用 IPv4 は維持する。Private Subnet 化、NAT Gateway、新規 VPC Endpoint、WAF、Shield Advanced は導入しない。配信有効時の Trivy は WAF 未設定を High と判定する。配布保留とし、[検証記録](tasks.md#no4-の確認記録)に残す。SG 設定の逸脱やアプリ層の過負荷には継続的な監視と別途の防御検討が必要。

ALB からタスク、タスク間、local の HTTP には通信の秘匿性がない。署名は本文を暗号化しない。内部の再暗号化、Service Connect、mTLS、Private CA、local の HTTPS 化は別課題。RDS の `REQUIRED` は接続先の身元を検証しないため、将来は RDS CA の配布・更新、信頼ストア、接続名と証明書の一致を確認して `VERIFY_IDENTITY` を検討する。[Connector/J の TLS モード](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-security.html)

ドメイン購入、本番構築、DB エンジン更新・置換、認証方式の刷新、API 契約の変更、無関係な改修は含めない。ドメイン管理と AWS 反映は利用者が担当する。
