import { createVuetify } from "vuetify";
import * as components from "vuetify/components";
import * as directives from "vuetify/directives";
import { aliases, mdi } from "vuetify/iconsets/mdi";
import { ja } from "vuetify/locale";

const light = {
  primary: "#165CD8",
  "on-primary": "#FFFFFF",
  "primary-hover": "#124BB4",
  "primary-light": "#EDF4FF",
  shadow: "#040D1B",
  sidebar: "#101E35",
  "sidebar-hover": "#233553",
  "sidebar-active": "#245DD0",
  "sidebar-text": "#C7D3E8",
  "on-sidebar": "#FFFFFF",
  background: "#F2F5FA",
  "on-background": "#152238",
  surface: "#FFFFFF",
  "on-surface": "#152238",
  "on-surface-variant": "#56657A",
  border: "#DEE5EF",
  accent: "#56657A",
  secondary: "#354F78",
  info: "#165CD8",
  success: "#11704F",
  warning: "#985000",
  error: "#B22437",
};

const dark = {
  ...light,
  primary: "#98BEFF",
  "on-primary": "#09224F",
  "primary-hover": "#B7D2FF",
  "primary-light": "#213D65",
  sidebar: "#0C172B",
  background: "#101A2C",
  "on-background": "#EDF3FF",
  surface: "#19273D",
  "on-surface": "#EDF3FF",
  "on-surface-variant": "#B3C3DB",
  border: "#354761",
  accent: "#B3C3DB",
  secondary: "#AFC9F1",
  info: "#98BEFF",
  success: "#70DBB3",
  warning: "#FFC165",
  error: "#FF9BAA",
};

const input = { variant: "outlined", density: "comfortable", color: "primary" };

export default defineNuxtPlugin((nuxtApp) => {
  const vuetify = createVuetify({
    components,
    directives,
    icons: { defaultSet: "mdi", aliases, sets: { mdi } },
    locale: { locale: "ja", messages: { ja } },
    defaults: {
      VCard: { elevation: 0 },
      VTextField: input,
      VTextarea: input,
      VSelect: input,
      VCheckbox: { color: "primary" },
      VSwitch: { color: "primary" },
      VDataTable: { density: "comfortable" },
    },
    theme: {
      defaultTheme: "light",
      themes: {
        light: { dark: false, colors: light },
        dark: { dark: true, colors: dark },
      },
    },
  });

  nuxtApp.vueApp.use(vuetify);
  nuxtApp.provide("vuetifyInstance", vuetify);
});
