<template>
  <v-dialog
    :model-value="modelValue"
    :persistent="busy"
    :aria-label="title"
    max-width="620"
    scrollable
    @update:model-value="requestDiscard('close')"
  >
    <v-card class="list-editor">
      <v-card-title>{{ title }}</v-card-title>
      <v-divider />
      <v-card-text>
        <v-form ref="form" :disabled="busy" autocomplete="off" @submit.prevent="submit">
          <slot />
        </v-form>
        <v-alert v-if="error" type="error" variant="tonal" class="mt-3">{{ error }}</v-alert>
      </v-card-text>
      <v-divider />
      <v-card-actions>
        <v-btn :disabled="busy" @click="requestDiscard('reset')">リセット</v-btn>
        <v-spacer />
        <v-btn :disabled="busy" @click="requestDiscard('close')">取消</v-btn>
        <v-btn
          v-if="canSave"
          color="primary"
          variant="flat"
          :loading="busy"
          :disabled="busy"
          @click="submit(form.validate())"
        >{{ submitLabel }}</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
  <v-dialog :model-value="!!pending" max-width="400" @update:model-value="pending = null">
    <v-card>
      <v-card-title>変更の破棄</v-card-title>
      <v-card-text>{{ discardMessage }}</v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn @click="pending = null">編集を続ける</v-btn>
        <v-btn color="error" variant="flat" @click="discard(pending)">破棄する</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>

<script setup>
import { nextTick, ref, watch } from "vue";
import { useRouter } from "#imports";

const props = defineProps({
  canSave: Boolean,
  modelValue: Boolean, title: String, dirty: Boolean,
  busy: Boolean, error: String, submitLabel: String,
});
const emit = defineEmits(["update:modelValue", "submit", "reset"]);
const form = ref(null);
const pending = ref(null);
const router = useRouter();
const discardMessage = "保存していない変更を破棄しますか？";

async function submit(validation) {
  const { valid } = await validation;
  if (valid && props.canSave && !props.busy && props.modelValue) emit("submit");
}

function requestDiscard(action) {
  if (props.busy) return;
  if (props.dirty) pending.value = action;
  else discard(action);
}

async function discard(action) {
  pending.value = null;
  if (action === "close") emit("update:modelValue", false);
  else {
    emit("reset");
    await nextTick();
    form.value.resetValidation();
  }
}

// セッション切れ・ログアウトによるログイン画面への遷移は妨げない。
watch(() => props.modelValue && props.dirty, (dirty, _, onCleanup) => {
  if (!dirty) return;
  const removeGuard = router.beforeEach(to => to.path === "/login" || window.confirm(discardMessage));
  function beforeUnload(event) {
    event.preventDefault();
    event.returnValue = true;
  }
  window.addEventListener("beforeunload", beforeUnload);
  onCleanup(() => {
    removeGuard();
    window.removeEventListener("beforeunload", beforeUnload);
  });
}, { immediate: true });
</script>

<style>
.list-editor .v-input { margin-bottom: 8px; }
.list-editor .v-input:has(:required) .v-label::after {
  content: "必須";
  font-size: 11px;
  color: rgb(var(--v-theme-error));
  margin-inline-start: 6px;
}
</style>
