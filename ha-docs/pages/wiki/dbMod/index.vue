<template>
  <div>
    <v-row>
      <v-col sm="12">
        <AppBreadCrumbs :items="breadcrumbs" />
      </v-col>
    </v-row>
    <v-row>
      <v-col sm="12">
        <AppContentsTitle :title="breadcrumbs[breadcrumbs.length - 1].text" />
      </v-col>
    </v-row>
    <v-row align="center">
      <v-col sm="12">
        <div class="text-left">
          <v-expansion-panels multiple>
            <v-expansion-panel>
              <v-expansion-panel-header class="text-subtitle-1">テーブル追加</v-expansion-panel-header>
              <v-expansion-panel-content class="text-body-2">
                <details>
                  <summary>DB側対応</summary>
                  <ol>
                    <li>ha-docs/db/DB.xlsx と ha-docs/store/db.js の定義を更新する。</li>
                    <li>
                      ha-db/src/main/resources/db/migration に新しいバージョンの
                      CREATE TABLE 文を追加する。適用済みの SQL は変更しない。
                    </li>
                    <li>
                      <a href="https://github.com/kohei-okazaki/work-3g/blob/HEAD/ha-build/README.md#flywayの手動実行">Flywayの手動実行</a>
                      を参照し、ローカル MySQL に反映する。
                    </li>
                  </ol>
                </details>
                <br />
                <details>
                  <summary>Java側対応</summary>
                  <ol>
                    <li>Flyway の DDL を正として、Codex で ha-db を編集する。追加するテーブルの Entity、Key、Example、Mapper と同名の Mapper XML を用意する。</li>
                    <li>物理テーブル名の大文字・小文字、列の型、主キー、ResultMap を DDL と照合する。</li>
                    <li>単一テーブルの検索と更新はテーブル別 Mapper にまとめ、類似クラスを増やさない。</li>
                    <li>ha-db/coverage.md に従い、Mapper の契約と専用 MySQL での実行結果を確認する。</li>
                  </ol>
                </details>
              </v-expansion-panel-content>
            </v-expansion-panel>

            <v-expansion-panel>
              <v-expansion-panel-header class="text-subtitle-1">カラム追加</v-expansion-panel-header>
              <v-expansion-panel-content class="text-body-2">
                <details>
                  <summary>DB側対応</summary>
                  <ol>
                    <li>ha-docs/db/DB.xlsx と ha-docs/store/db.js の定義を更新する。</li>
                    <li>
                      ha-db/src/main/resources/db/migration に新しいバージョンの
                      ALTER TABLE 文を追加する。適用済みの SQL は変更しない。
                    </li>
                    <li>
                      <a href="https://github.com/kohei-okazaki/work-3g/blob/HEAD/ha-build/README.md#flywayの手動実行">Flywayの手動実行</a>
                      を参照し、ローカル MySQL に反映する。
                    </li>
                  </ol>
                </details>
                <br />
                <details>
                  <summary>Java側対応</summary>
                  <ol>
                    <li>Flyway の DDL を正として、Codex で ha-db を編集する。既存の Entity、Example、Mapper XML を直接修正し、必要に応じて Key と Mapper も更新する。</li>
                    <li>物理テーブル名の大文字・小文字、列の型、主キー、ResultMap を DDL と照合する。</li>
                    <li>単一テーブルの検索と更新はテーブル別 Mapper にまとめ、類似クラスを増やさない。</li>
                    <li>ha-db/coverage.md に従い、Mapper の契約と専用 MySQL での実行結果を確認する。</li>
                  </ol>
                </details>
              </v-expansion-panel-content>
            </v-expansion-panel>

            <v-expansion-panel>
              <v-expansion-panel-header class="text-subtitle-1">DML作成</v-expansion-panel-header>
              <v-expansion-panel-content class="text-body-2">
                <details>
                  <summary>DB側対応</summary>
                  <ol>
                    <li>
                      <p>ha-docs/db/DB.xlsx に以下を対応</p>
                      <ol>
                        <li>
                          新規追加の場合、既存シートをコピーしテーブル名をDMLの物理名を指定しレコードを記載
                        </li>
                        <li>既存DMLにレコード追加の場合、レコードを追記</li>
                      </ol>
                    </li>
                    <li>
                      <p>
                        ha-tools/README.md の手順で ha-tools/db/main.py を実行し、ha-docs/db/dml の出力を確認する。
                      </p>
                    </li>
                    <li>
                      <p>
                        ha-db/src/main/resources/db/migrationに新しいバージョンのsqlファイルを作成
                      </p>
                      <p>ファイル内容はJavaで作成したDMLを追記</p>
                    </li>
                    <li>
                      <p>以下のコマンドをwsl上で実行</p>
                      <ol>
                        <li><kbd>bash ha-build/docker/docker.sh build</kbd>（リポジトリルートから実行）</li>
                      </ol>
                    </li>
                  </ol>
                </details>
              </v-expansion-panel-content>
            </v-expansion-panel>
          </v-expansion-panels>
        </div>
      </v-col>
    </v-row>
  </div>
</template>
<script>
import AppBreadCrumbs from "~/components/AppBreadCrumbs.vue";
import AppContentsTitle from "~/components/AppContentsTitle.vue";

export default {
  // Wikiのレイアウトを適用
  layout: "wikiLayout",
  components: {
    AppBreadCrumbs,
    AppContentsTitle,
  },
  data: function () {
    return {
      breadcrumbs: [
        {
          text: "Top",
          disabled: false,
          href: "/",
        },
        {
          text: "Wiki",
          disabled: false,
          href: "/wiki",
        },
        {
          text: "DB変更手順",
          disabled: true,
          href: "/wiki/dbMod",
        },
      ],
    };
  },
};
</script>
<style scoped></style>
