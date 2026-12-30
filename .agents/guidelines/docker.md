# Docker / Docker Compose

- [Compose](../../ha-tools/docker/docker-compose.yml) はルートで `docker compose --project-directory . -f ha-tools/docker/docker-compose.yml config --quiet` を確認する。ベース更新時は `build --pull` を使い、Dashboard・Batch は開発用と配布用の両ステージを[検査する](../../ha-docs/verification.md#脆弱性検査)。`docker.sh build` はサービスも起動する。
- 共通の事前許可が必要な操作には、コンテナ・イメージ・ボリュームの削除、prune、重要なサービスの再起動を含む。
