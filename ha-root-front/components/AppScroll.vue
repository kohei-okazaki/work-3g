<template>
  <transition name="fade">
    <v-btn
      v-scroll="onScroll"
      v-show="fab"
      @click="toTop"
      aria-label="ページの先頭へ"
      icon="mdi-arrow-up"
      position="fixed"
      class="bottom-0 right-0 ma-4"
      size="42"
      color="primary"
    />
  </transition>
</template>

<script>
export default {
  data: function () {
    return {
      fab: false,
    };
  },
  methods: {
    toTop: function () {
      this.$vuetify.goTo(0);
    },
    onScroll: function (e) {
      if (typeof window === "undefined") {
        return;
      }
      const top = window.pageYOffset || e.target.scrollTop || 0;
      this.fab = top > 100;
    },
  },
};
</script>

<style scoped>
.fade-enter-active,
.fade-leave-active {
  transition: 180ms;
}
.fade-enter-from,
.fade-leave-to {
  opacity: 0;
  transform: scale(0);
}
</style>
