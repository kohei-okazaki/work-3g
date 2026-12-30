<script setup>
import { defaultSource } from "~/lib/navigation.mjs";
</script>

<template>
  <div>
    <v-row align="center">
      <v-col sm="12">
        <p>以下のコマンドはWSL2のシェルで、リポジトリルートから実行します。</p>

        <h2>バッチイメージのビルド</h2>
        <pre><code>docker compose --project-directory . -f ha-tools/docker/docker-compose.yml build --pull ha-batch</code></pre>
        <p>
          共通モジュールや単体のJARを作成する場合は
          <a :href="defaultSource + 'ha-tools/docker/README.md#mavenでのビルド'">Mavenでのビルド</a>
          を参照してください。
        </p>

        <h2>ドキュメントサイトの起動・静的生成</h2>
        <p>WSL2に <kbd>ha-docs/package.json</kbd> の <kbd>engines</kbd> に合う Node.js と npm を用意します。</p>
        <pre><code>cd ha-docs
npm ci
npm run dev</code></pre>
        <p>
          開発サーバーは <kbd>http://localhost:8085</kbd> です。静的ファイルを生成する場合は、
          <kbd>ha-docs</kbd> で <kbd>npm run generate</kbd> を実行します。
          出力先は <kbd>ha-docs/.output/public/</kbd> です。
        </p>
      </v-col>
    </v-row>
  </div>
</template>
