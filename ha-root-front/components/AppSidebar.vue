<template>
  <v-navigation-drawer
    id="sidebar"
    class="sidebar"
    tag="aside"
    color="sidebar"
    :width="mobile ? 272 : 224"
    :rail-width="64"
    :rail="rail"
    :temporary="mobile"
    :permanent="!mobile"
    :model-value="!mobile || open"
    disable-resize-watcher
    touchless
    @update:model-value="!$event && closeDrawer()"
    @keydown.esc="closeDrawer"
  >
    <template #prepend>
      <div class="sidebar-brand">
        <AppTop :compact="rail" @click="closeDrawer" />
        <v-btn
          v-if="mobile"
          ref="closeButton"
          icon="mdi-close"
          variant="text"
          aria-label="メニューを閉じる"
          @click="closeDrawer"
        />
      </div>
    </template>
    <nav aria-label="メインメニュー" :class="{ rail }">
      <div v-for="group in navigation" :key="group.category" class="menu-group">
        <h2 v-if="!rail">{{ group.category }}</h2>
        <v-tooltip
          v-for="item in group.items"
          :key="item.to"
          :disabled="!rail"
          :text="menuLabel(item)"
          location="right"
        >
          <template #activator="{ props }">
            <NuxtLink
              v-bind="props"
              :to="item.to"
              :aria-label="menuLabel(item)"
              class="menu-link"
              @click="closeDrawer"
            >
              <v-icon :icon="item.icon" size="20" />
              <span v-if="!rail">{{ item.label }}</span>
              <span v-if="hasNotice(item)" class="notice-count" aria-hidden="true">
                {{ rail && notice.count > 99 ? "99+" : notice.count.toLocaleString("ja-JP") }}
              </span>
            </NuxtLink>
          </template>
        </v-tooltip>
      </div>
    </nav>
  </v-navigation-drawer>
</template>

<script setup>
import { ref, watch } from "vue";
import { useInquiryNotice } from "../composables/useInquiryNotice.js";
import { navigation } from "../utils/navigation.js";

const props = defineProps({ open: Boolean, rail: Boolean, mobile: Boolean });
const emit = defineEmits(["close"]);
const notice = useInquiryNotice();
const route = useRoute();

// 運用概要ではカードの初回取得を共有し、他画面への直リンク時はここで取得する。
watch(() => notice.reader, reader => {
  if (reader && route.path !== "/") notice.load();
}, { immediate: true });

function hasNotice(item) {
  return item.to === "/inquiry" && notice.count > 0;
}

function menuLabel(item) {
  return hasNotice(item) ? `${item.label} 未対応${notice.count.toLocaleString("ja-JP")}件` : item.label;
}

function closeDrawer() {
  if (props.open) emit("close");
}

const closeButton = ref();
watch(() => props.open, (open) => {
  if (open) closeButton.value?.$el.focus();
}, { flush: "post" });
</script>

<style scoped>
.sidebar {
  border: none;
  transition-duration: 180ms;
  --v-navigation-drawer-scrim-opacity: 0.45;
}
.sidebar-brand {
  height: var(--header-height);
  padding: 0 15px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid rgba(var(--v-theme-sidebar-text), 0.14);
}
nav {
  padding: 18px 12px;
  color: rgb(var(--v-theme-sidebar-text));
}
.menu-group + .menu-group {
  margin-top: 20px;
}
.menu-group h2 {
  margin: 0 12px 6px;
  font-size: 12px;
  font-weight: 600;
  color: rgba(var(--v-theme-sidebar-text), 0.76);
}
.menu-link {
  display: flex;
  align-items: center;
  position: relative;
  gap: 12px;
  padding: 0 12px;
  min-height: 42px;
  margin: 2px 0;
  border-radius: 6px;
  text-decoration: none;
  white-space: nowrap;
  color: inherit;
  font-weight: 500;
  transition: background-color 160ms;
}
.menu-link:hover {
  background: rgb(var(--v-theme-sidebar-hover));
}
.menu-link[aria-current="page"] {
  background: rgb(var(--v-theme-sidebar-active));
  color: rgb(var(--v-theme-on-sidebar));
  font-weight: 700;
}
.menu-link[aria-current="page"]::before {
  content: "";
  position: absolute;
  left: 0;
  height: 18px;
  width: 3px;
  background: currentColor;
  border-radius: 0 2px 2px 0;
}
.rail {
  padding-inline: 10px;
}
.notice-count {
  margin-left: auto;
  padding: 2px 7px;
  min-width: 22px;
  border-radius: 12px;
  background: #ffc165;
  color: #101e35;
  font-size: 12px;
  font-weight: 700;
  text-align: center;
  line-height: 18px;
}
.rail .notice-count {
  position: absolute;
  top: 0;
  right: -4px;
  min-width: 16px;
  padding: 0 4px;
  font-size: 10px;
  line-height: 16px;
}
.rail .menu-link {
  justify-content: center;
}
.rail .menu-group + .menu-group {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid rgba(var(--v-theme-sidebar-text), 0.18);
}
@media (max-width: 959px) {
  .menu-link { min-height: 46px; }
}
</style>
