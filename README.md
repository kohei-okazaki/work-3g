# work-3g
健康管理アプリ  

## 01_構成図

### 健康情報登録フロー
![healthinfo_flow](ha-tools/other_tools/png/healthinfo_flow.png)

## 02_環境構築手順

ローカル開発にはWSL2とDocker Composeを使用します。WSL2のシェルを開き、リポジトリのルートからビルドと起動を行います。初期設定、Mavenビルド、Flywayの手動操作、バッチの入力ファイル配置は [ローカル開発手順](ha-build/README.md) を参照してください。

ドキュメントサイトの起動・静的ファイル生成にはWSL2上のNode.jsとnpmを使用します。[ha-docsの手順](ha-docs/README.md#build-setup)

## 03_Project構成
### ha-api  
健康管理のAPI。  
  - Java25
  - SpringBoot

### ha-calc-api
健康情報計算APIの実装・CloudFormation定義・ビルド・デプロイ処理を管理。
  - Python3.14
  - AWS Lambda
  - Amazon API Gateway

### ha-dashboard  
健康管理のダッシュボード。   
  - Java25
  - SpringBoot
  - thymeleaf

### ha-batch  
健康管理のBatch処理。   
  - Java25
  - SpringBatch

### ha-root  
健康管理アプリの管理者用サイト。   
  - Java25
  - SpringBoot
  - Vue.js

### ha-business  
以下のプロジェクトで共通的に使うbusinessロジックを定義。  
| プロジェクト名 |
| :---- |
| ha-api |
| ha-batch |
| ha-dashboard |
| ha-root |

### ha-db  
以下のMavenプロジェクトで共通的に使うTableに対応したEntityとMapperのみを定義。  
環境へのDB反映は本プロジェクトよりFlywayで行う。

V1.0.5 から一般ユーザと管理者のパスワードを BCrypt に統一する。旧 SHA-256 の保存値ではログインできない。アカウントを引き継がない環境で [切り替え・復旧手順](ha-docs/content/04_plans/1279/plan.md) を確認する。
| プロジェクト名 |
| :---- |
| ha-api |
| ha-batch |
| ha-business |
| ha-dashboard |
| ha-root |

### ha-common  
以下のMavenプロジェクトで共通的に使う共通処理を定義。  
| プロジェクト名 |
| :---- |
| ha-api |
| ha-batch |
| ha-business |
| ha-dashboard |
| ha-db |
| ha-root |

### ha-tools  
DB定義からのDDL/DML生成、API自動テスト、ローカル開発用の補助ツールを管理。

### ha-pom  
以下のプロジェクトで共通的に使う外部ライブラリを定義したpomプロジェクト。
| プロジェクト名 |
| :---- |
| ha-api |
| ha-batch |
| ha-business |
| ha-common |
| ha-dashboard |
| ha-db |
| ha-root |

### ha_track
健康情報蓄積用プロジェクト（サービス名：ha-track）。
  - Python3.14.8
  - Django rest framework

### ha-build  
[ha-build](ha-build/README.md) でWSL2上のローカル開発用Docker Compose設定と起動スクリプトを管理。

### ha-infra
[ha-infra](ha-infra/README.md) でAWSのTerraform定義とCI/CDのビルド仕様・デプロイスクリプトを管理。

### ha-docs  
API設計書・DB定義・AWSローカル検証資料とドキュメントサイトを管理。
