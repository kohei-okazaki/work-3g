<template>
  <div>
    <v-row justify="center">
      <v-col sm="12">
        <v-text-field v-model="search" append-icon="mdi-magnify" label="検索条件" single-line></v-text-field>
        <v-data-table
          fixed-header
          density="compact"
          :mobile="false"
          :headers="headers"
          :items="tableList"
          :search="search"
          :items-per-page="1000"
        >
          <!-- v-slotの書き方は以下でないとESLintでエラーになる -->
          <template v-slot:[`item.primaryKey`]="{ item }">
            <v-icon v-if="item.primaryKey" color="success">mdi-check</v-icon>
            <v-icon v-else>mdi-minus</v-icon>
          </template>
          <template v-slot:[`item.sequence`]="{ item }">
            <v-icon v-if="item.sequence" color="success">mdi-check</v-icon>
            <v-icon v-else>mdi-minus</v-icon>
          </template>
          <template v-slot:[`item.crypt`]="{ item }">
            <v-icon v-if="item.crypt" color="success">mdi-check</v-icon>
            <v-icon v-else>mdi-minus</v-icon>
          </template>
          <template v-slot:[`item.notNull`]="{ item }">
            <v-icon v-if="item.notNull" color="success">mdi-check</v-icon>
            <v-icon v-else>mdi-minus</v-icon>
          </template>
        </v-data-table>
      </v-col>
    </v-row>
  </div>
</template>

<script>
export default {
  watch: {
    search() {
      this.$el.querySelector(".v-table__wrapper")?.scrollTo({ top: 0 });
    },
  },
  data: function () {
    return {
      headers: [
        {
          title: "テーブル名(論理名)",
          value: "logicalTableName",
        },
        {
          title: "テーブル名(物理名)",
          value: "physicalTableName",
        },
        {
          title: "Pキー",
          value: "primaryKey",
          filterable: false,
        },
        {
          title: "シーケンス",
          value: "sequence",
          filterable: false,
        },
        {
          title: "暗号化",
          value: "crypt",
          filterable: false,
        },
        {
          title: "必須",
          value: "notNull",
          filterable: false,
        },
        {
          title: "カラム名(論理名)",
          value: "logicalColumnName",
        },
        {
          title: "カラム名(物理名)",
          value: "physicalColumnName",
        },
        {
          title: "型",
          value: "type",
          filterable: false,
        },
        {
          title: "サイズ",
          value: "size",
          filterable: false,
        },
        {
          title: "デフォルト値",
          value: "default",
          filterable: false,
        },
      ],
      tableList: [],
      search: "",
    };
  },
  mounted: function () {
    // テーブル情報のリストを取得
    let tableList = this.$store.state.db.tables;
    for (var i = 0; i < tableList.length; i++) {
      let table = tableList[i];
      let columnList = table.columns;
      for (var j = 0; j < columnList.length; j++) {
        let column = columnList[j];

        // テーブルとカラム情報を1行にまとめる
        let record = {
          logicalTableName: table.logicalName,
          physicalTableName: table.physicalName,
          primaryKey: column.primaryKey,
          sequence: column.sequence,
          crypt: column.crypt,
          notNull: column.notNull,
          logicalColumnName: column.logicalName,
          physicalColumnName: column.physicalName,
          type: column.type,
          size: column.size,
          default: column.default,
        };
        this.tableList.push(record);
      }
    }
  },
};
</script>
