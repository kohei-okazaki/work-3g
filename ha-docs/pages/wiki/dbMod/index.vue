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
          <p>
            Java 側の変更は
            <a href="https://github.com/kohei-okazaki/work-3g/blob/HEAD/.agents/guidelines/database.md">DB 開発規約</a>
            に従い、変更した SQL とマッピングを
            <a href="https://github.com/kohei-okazaki/work-3g/blob/HEAD/ha-db/coverage.md">JUnit と専用 MySQL</a>
            で検証する。
          </p>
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
                      <a href="https://github.com/kohei-okazaki/work-3g/blob/HEAD/ha-tools/docker/README.md#flywayの手動実行">Flywayの手動実行</a>
                      を参照し、ローカル MySQL に反映する。
                    </li>
                  </ol>
                </details>
                <br />
                <details>
                  <summary>Java側対応</summary>
                  <ol>
                    <li>追加したテーブルを使う業務と、読み書きする列を確認する。</li>
                    <li>Flyway の DDL でテーブル名・主キー・列の型を確認し、必要な型とテーブル別 Mapper、同名の XML に業務で使う操作を実装する。</li>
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
                      <a href="https://github.com/kohei-okazaki/work-3g/blob/HEAD/ha-tools/docker/README.md#flywayの手動実行">Flywayの手動実行</a>
                      を参照し、ローカル MySQL に反映する。
                    </li>
                  </ol>
                </details>
                <br />
                <details>
                  <summary>Java側対応</summary>
                  <ol>
                    <li>追加列の型、NULL の可否、既定値を Flyway の DDL で確認する。</li>
                    <li>対象列を扱う Entity、検索条件、取得専用 DTO と既存 Mapper の SQL・結果マッピングを見直す。</li>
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
                      <p>作成した SQL ファイルに、確認済みの DML を記載する。</p>
                    </li>
                    <li>
                      <p>以下のコマンドをwsl上で実行</p>
                      <ol>
                        <li><kbd>bash ha-tools/docker/docker.sh build</kbd>（リポジトリルートから実行）</li>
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
