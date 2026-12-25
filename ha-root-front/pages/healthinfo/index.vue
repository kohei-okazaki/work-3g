<template>
  <div>
    <AppList
      :list="list"
      title="健康情報一覧"
      icon="mdi-heart-pulse"
      :headers="headers"
      :fields="fields"
      item-key="seq_health_info_id"
      detail-title="健康情報"
      detail-label="健康情報の詳細を表示"
      :busy="editor.busy"
    >
      <template #[`item.seq_health_info_id`]="{ item, open }">
        <button type="button" class="list-link" @click="open(item)">
          {{ item.seq_health_info_id }}
        </button>
        <div class="d-md-none text-caption text-on-surface-variant">
          {{ item.height }} cm / {{ item.weight }} kg
        </div>
      </template>
      <template #[`item.edit_action`]="{ item }">
        <v-btn
          v-if="list.canWrite"
          icon="mdi-pencil"
          color="primary"
          variant="text"
          size="small"
          aria-label="健康情報を編集"
          :disabled="editor.busy || list.loading || list.stale"
          @click="editor.open(item)"
        />
      </template>
      <template #detail="{ item }">
        <dl class="detail-fields">
          <dt>健康情報ID</dt><dd>{{ item.seq_health_info_id }}</dd>
          <dt>利用者ID</dt><dd>{{ item.seq_user_id }}</dd>
          <dt>登録日時</dt><dd>{{ item.health_info_reg_date || "—" }}</dd>
          <template v-for="field in [...basic, ...measurements, ...calculated]" :key="field.key">
            <dt>{{ field.title }}</dt><dd>{{ item[field.key] ?? "—" }}</dd>
          </template>
          <dt>肥満度</dt><dd>{{ item.bmi_status?.message || "—" }}</dd>
        </dl>
      </template>
    </AppList>
    <AppEditDialog
      :can-save="list.canWrite && list.canRead"
      v-if="list.canRead && list.canWrite"
      v-model="editor.show"
      title="健康情報更新"
      :dirty="editor.dirty"
      :busy="editor.busy"
      :error="editor.error"
      submit-label="更新"
      @submit="editor.save"
      @reset="editor.reset"
    >
      <v-text-field
        v-for="field in basic"
        :key="field.key"
        v-model="editor.draft[field.key]"
        :label="field.label"
        :suffix="field.unit"
        inputmode="decimal"
        clearable
        required
        :rules="[required, validSize]"
      />
      <p class="text-body-2 mb-3">任意項目は空欄で解除できます。更新時に健康指標を再計算します。</p>
      <v-text-field
        v-for="field in measurements"
        :key="field.key"
        v-model="editor.draft[field.key]"
        :label="field.title"
        inputmode="decimal"
        clearable
        :rules="[value => validMeasurement(field.key, value)]"
      />
    </AppEditDialog>
  </div>
</template>

<script setup>
import { computed } from "vue";
import { usePagedList } from "~/composables/usePagedList.js";
import { useRowEdit } from "~/composables/useRowEdit.js";

const list = usePagedList("healthinfo", "health_info_list", "健康情報を取得できませんでした");
const fields = [
  { key: "seq_health_info_id", label: "健康情報ID" },
  { key: "seq_user_id", label: "利用者ID" },
];
const basic = [
  { key: "height", label: "身長", unit: "cm", title: "身長 (cm)" },
  { key: "weight", label: "体重", unit: "kg", title: "体重 (kg)" },
];
const measurements = [
  { title: "体脂肪率 (%)", key: "body_fat_percentage" },
  { title: "筋肉量 (kg)", key: "muscle_mass" },
  { title: "腹囲 (cm)", key: "waist_circumference" },
];
const calculated = [
  { title: "BMI", key: "bmi" },
  { title: "標準体重 (kg)", key: "standard_weight" },
  { title: "体脂肪量 (kg)", key: "body_fat_mass" },
  { title: "除脂肪体重 (kg)", key: "lean_body_mass" },
];
const headers = computed(() => [
  ...fields.map(({ label, key }) => ({ title: label, key })),
  ...basic.map(({ title, key }) => ({ title, key, align: "end", secondary: true })),
  ...(list.canWrite ? [{ title: "編集", key: "edit_action", sortable: false }] : []),
  ...[...calculated, ...measurements].map(field => ({ ...field, align: "end", secondary: true })),
  { title: "肥満度", key: "bmi_status.message", secondary: true },
  { title: "登録日時", key: "health_info_reg_date", secondary: true },
]);

const editor = useRowEdit(list, {
  resource: "healthinfo",
  itemKey: "seq_health_info_id",
  name: "健康情報",
  toDraft: item => Object.fromEntries(
    [...basic, ...measurements].map(({ key }) => [key, item[key] ?? ""]),
  ),
  toPayload: (draft, item) => ({
    seq_user_id: item.seq_user_id,
    height: draft.height,
    weight: draft.weight,
    ...Object.fromEntries(measurements.map(({ key }) => {
      const value = draft[key];
      return [key, value == null || value === "" ? null : Number(value)];
    })),
  }),
});

const required = value => !!value || "必ず入力してください";
const validSize = value =>
  (Number(value) > 0 && Number(value) <= 999999999) || "0より大きく999999999以下の数を入力してください";

function validMeasurement(key, value) {
  if (value == null || value === "") return true;
  if (!/^[0-9]{1,3}([.][0-9]{1,3})?$/.test(value) || Number(value) <= 0) {
    return "正の数を整数3桁、小数3桁以内で入力してください";
  }
  if (key === "body_fat_percentage" && Number(value) >= 100) return "100未満で入力してください";
  if (key === "muscle_mass" && Number(value) > Number(editor.draft.weight)) {
    return "体重以下で入力してください";
  }
  return true;
}
</script>
