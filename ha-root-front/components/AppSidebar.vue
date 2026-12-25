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
          :text="item.label"
          location="right"
        >
          <template #activator="{ props }">
            <NuxtLink
              v-bind="props"
              :to="item.to"
              :aria-label="item.label"
              class="menu-link"
              @click="closeDrawer"
            >
              <v-icon :icon="item.icon" size="20" />
              <span v-if="!rail">{{ item.label }}</span>
            </NuxtLink>
          </template>
        </v-tooltip>
      </div>
    </nav>
  </v-navigation-drawer>
</template>

<script setup>
import { ref, watch } from "vue";
import { navigation } from "../utils/navigation.js";

const props = defineProps({ open: Boolean, rail: Boolean, mobile: Boolean });
const emit = defineEmits(["close"]);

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
