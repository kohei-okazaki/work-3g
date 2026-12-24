<template>
  <div>
    <v-row justify="center">
      <v-col class="text-left" sm="12">
        <v-alert type="info" variant="tonal" border="start" closable>簡易的にDBを検索するSQLを作成するツール。<br />以下に当たる部分を指定し作成ボタンでSQLを作成
          <ul>
            <li>テーブル名</li>
            <li>WHERE句</li>
          </ul>
        </v-alert>
      </v-col>
    </v-row>

    <v-form ref="sqlForm">
      <v-row>
        <v-col class="text-left" sm="12" md="6">
          <v-select :items="tables" return-object clearable label="検索対象テーブル名" item-title="logicalName"
            item-value="physicalName" v-model="selectedTable" @update:model-value="setColumns"></v-select>
        </v-col>
      </v-row>
      <v-row v-if="selectedTable != null">
        <v-col class="text-left" sm="12" md="6">
          <v-select :items="columns" return-object clearable label="検索対象カラム名" item-title="logicalName"
            item-value="physicalName" v-model="selectedColumn"></v-select>
        </v-col>
        <v-col class="text-left" sm="12" md="6">
          <v-text-field label="検索対象カラムの値" clearable v-model="selectedColumnValue"></v-text-field>
        </v-col>
      </v-row>
      <v-row v-if="
        selectedTable != null &&
        selectedColumn != null &&
        selectedColumnValue != null
      ">
        <v-col class="text-left" sm="12">
          <v-btn color="info" @click="createSql">SQL生成</v-btn>
        </v-col>
      </v-row>
      <v-row v-if="sql != null">
        <v-col class="text-left" sm="12">
          <v-textarea label="SQL" v-model="sql" readonly />
        </v-col>
      </v-row>
    </v-form>
  </div>
</template>

<script>
export default {
  data: function () {
    return {
      tables: this.$store.state.db.tables,
      columns: [],
      selectedTable: null,
      selectedColumn: null,
      selectedColumnValue: null,
      sql: null,
    };
  },
  methods: {
    setColumns: function (selectedTable) {
      const table =
        selectedTable === undefined ? this.selectedTable : selectedTable;

      if (table == null) {
        // 選択テーブル名がnullの場合
        this.columns = [];
        this.selectedColumn = null;
        return;
      }
      this.columns = table.columns;
    },
    createSql: function () {
      this.sql =
        "SELECT * FROM " +
        this.selectedTable.physicalName +
        " WHERE " +
        this.selectedColumn.physicalName +
        " = '" +
        this.selectedColumnValue +
        "';";
    },
  },
};
</script>
