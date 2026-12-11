# Docker・Docker Compose

ルートの `Dockerfile.*`、`.dockerignore`、`ha-build/docker/docker-compose.yml`、使用する buildspec または ECS タスク定義を対応付ける。ビルド段階と実行イメージ、開発用とクラウド用の定義を区別する。Docker MCP はローカルの読み取り操作で使用し、安全な構成確認ができない場合は追跡済みファイルと公式資料で確認する。

- 最終ステージの `USER` とベースイメージの既定、Compose／ECS の上書きを確認する。`privileged`、追加 capability、ホストネットワーク、Docker ソケット、書き込み可能なマウントを確認し、権限が必要な処理を特定する。
- ベースイメージの出所、タグ・ダイジェストと更新方法、ビルド・実行時依存の固定、不要なツールとパッケージの残存を確認する。イメージに関する脆弱性を述べる場合は該当するイメージ・パッケージ版とベンダー情報を照合する。
- `ARG`・`ENV`・`COPY`・レイヤー・ログへのシークレット混入を確認する。Compose や CI が選ぶビルドコンテキストと `.dockerignore` を突き合わせ、`.env`、認証情報、state、ヘルスデータのサンプル、不要な成果物が含まれる範囲を確認する。
- Dockerfile の `EXPOSE`、Compose の `ports` とバインド先、AWS の Security Group と実際の入口を区別する。DB や Actuator 等で外部へ露出する可能性と、対象環境で必要な通信を照合する。

公式資料は [Docker Build ベストプラクティス](https://docs.docker.com/build/building/best-practices/)と [Build Secrets](https://docs.docker.com/build/building/secrets/)を参照する。Compose の挙動はプロジェクトの実行版と適用ファイルを確認する。
