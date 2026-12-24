<template>
  <div>
    <v-form ref="sqlForm">
      <v-row>
        <v-col class="text-left" sm="12" md="6">
          <v-select :items="tables" return-object clearable label="テーブル名" item-title="logicalName"
            item-value="physicalName" v-model="table" @update:model-value="setColumns"></v-select>
        </v-col>
        <v-col class="text-left" sm="12" md="6">
          <v-select :items="columns" return-object clearable label="カラム名" item-title="logicalName"
            item-value="physicalName" v-model="column"></v-select>
        </v-col>
      </v-row>
      <v-row v-if="table != null && column != null">
        <v-col class="text-left" sm="12">
          <v-btn color="info" @click="createSql">SQL生成</v-btn>
        </v-col>
      </v-row>
      <v-row v-if="sql != null">
        <v-col class="text-left" sm="12">
          <v-textarea label="SQL" v-model="sql" readonly></v-textarea>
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
      table: null,
      column: null,
      sql: null,
    };
  },
  methods: {
    setColumns: function (selectedTable) {
      const table = selectedTable === undefined ? this.table : selectedTable;

      if (table == null) {
        // 選択テーブル名がnullの場合
        this.columns = [];
        this.column = null;
        return;
      }
      this.columns = table.columns;
    },
    createSql: function () {
      this.sql =
        "ALTER TABLE " +
        this.table.physicalName +
        " DROP " +
        this.column.physicalName +
        ";";
    },
  },
};
</script>
