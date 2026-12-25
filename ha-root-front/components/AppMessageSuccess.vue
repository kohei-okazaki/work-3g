<template>
  <v-alert
    class="pushable mb-4"
    type="success"
    :variant="isOutlined ? 'outlined' : 'tonal'"
    closable
    @click="clear"
    @click:close="clear"
    @mouseover="isOutlined = true"
    @mouseleave="isOutlined = false"
  >{{ data.message }}</v-alert>
</template>

<script>
export default {
  props: {
    // isSuccessとmessageを持つオブジェクトを渡すこと
    data: Object,
  },
  data: function () {
    return {
      isOutlined: false,
    };
  },
  methods: {
    clear: function () {
      this.data.isSuccess = false;
    },
  },
};
</script>
