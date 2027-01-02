<script setup>
import { categories, shortcuts } from "~/lib/navigation.mjs";
import { menuArticles } from "~/lib/menu.mjs";

const menu = inject("articleMenu");
const groups = computed(() => menu.value.map(group => ({
  key: group.key, title: group.title, pages: menuArticles([group]),
})).filter(group => group.pages.length));
const cards = computed(() => categories.flatMap(item => {
  if (!item.file || !menu.value.length) return [item];
  const group = groups.value.find(group => item.to.startsWith(group.key));
  if (!group) return [];
  const entry = group.pages.find(page => page.to === item.to) || group.pages[0];
  return [{ ...item, to: entry.to, count: group.pages.length }];
}));
</script>

<template>
  <div>
    <section class="hero">
      <div class="pulse" aria-hidden="true">
        <svg v-for="side in ['left', 'right']" :key="side" viewBox="0 0 320 100" fill="none">
          <path d="M0 55H105L121 40L139 68L160 10L180 86L196 48L207 55H303" />
          <circle cx="303" cy="55" r="4" />
        </svg>
      </div>
      <p>DEVELOPER GUIDE</p>
      <h1>健康管理アプリ <span>開発ガイド</span></h1>
      <AppSearch />
    </section>
    <section class="directory">
      <h2>カテゴリから探す</h2>
      <div class="categories">
        <NuxtLink v-for="item in cards" :key="item.to" :to="item.to" class="category">
          <span class="badge"><v-icon :icon="item.icon" size="25" /></span>
          <span>
            <strong>{{ item.title }}</strong>
            <span v-if="item.count" class="count">{{ item.count }} 件</span>
            <small>{{ item.description }}</small>
          </span>
          <v-icon :icon="item.to.startsWith('/') ? 'mdi-arrow-right' : 'mdi-open-in-new'" size="18" />
        </NuxtLink>
      </div>
      <nav aria-label="主要ドキュメント">
        <NuxtLink v-for="item in shortcuts" :key="item.to" :to="item.to">
          <v-icon :icon="item.icon" size="18" />
          {{ item.title }}
        </NuxtLink>
      </nav>
      <section v-if="groups.length" class="articles">
        <h2>ドキュメント一覧</h2>
        <details v-for="group in groups" :key="group.key" name="documents">
          <summary>{{ group.title }}<span class="count">{{ group.pages.length }} 件</span></summary>
          <ul>
            <li v-for="page in group.pages" :key="page.to">
              <NuxtLink :to="page.to" :prefetch="false">{{ page.articleTitle }}</NuxtLink>
            </li>
          </ul>
        </details>
      </section>
    </section>
  </div>
</template>

<style scoped>
.hero {
  position: relative;
  padding: clamp(48px, 7vh, 84px) 20px 56px;
  text-align: center;
  background: linear-gradient(var(--tint), var(--bg));
}

.pulse {
  display: flex;
  align-items: center;
  justify-content: space-between;
  position: absolute;
  inset: 0;
  pointer-events: none;
  color: var(--primary);
  background: radial-gradient(rgb(var(--v-theme-primary) / 13%) 1px, transparent 1px) center / 18px 18px;
  mask-image: linear-gradient(to right, transparent, black 9%, transparent 30%, transparent 70%, black 91%, transparent);
}

svg {
  width: 25%;
  stroke: currentColor;
  stroke-width: 1.6;
  opacity: .28;
  stroke-linejoin: round;
}

svg:last-child {
  transform: scaleX(-1);
}

circle {
  fill: currentColor;
}

.hero p {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: var(--primary);
  font: 700 12px/1.5 system-ui;
  letter-spacing: .18em;
}

.hero p::before,
.hero p::after {
  content: "";
  width: 28px;
  border-top: 1px solid currentColor;
  opacity: .5;
}

.hero h1 {
  font-size: clamp(26px, 3.3vw, 40px);
  font-weight: 750;
  margin: 12px 0 28px;
  letter-spacing: .025em;
}

.hero h1 span {
  color: var(--primary);
  white-space: nowrap;
}

.directory {
  width: min(100% - 48px, 1000px);
  margin: 0 auto 32px;
}

h2 {
  font-size: 22px;
  margin-bottom: 20px;
}

.categories {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px 20px;
}

.category {
  display: grid;
  grid-template-columns: auto 1fr auto;
  align-items: center;
  gap: 17px;
  padding: 20px;
  min-height: 102px;
  border: 1px solid var(--border);
  border-radius: 14px;
  background: var(--surface);
  transition: border-color .18s, background .18s;
}

.badge {
  display: grid;
  place-content: center;
  width: 48px;
  height: 48px;
  color: var(--primary);
  background: var(--tint);
  border-radius: 13px;
}

strong {
  font-size: 17px;
}

small {
  display: block;
  font-size: 13px;
  color: var(--muted);
  margin-top: 4px;
  line-height: 1.65;
  text-wrap: pretty;
}

.category>.v-icon {
  color: var(--muted);
  transition: transform .18s;
}

.category:hover,
.category:focus-visible {
  background: color-mix(in srgb, var(--tint) 45%, var(--surface));
  border-color: var(--primary);
}

.category:hover>.v-icon {
  transform: translateX(3px);
  color: var(--primary);
}

.count {
  color: var(--muted);
  font-size: 13px;
  font-weight: 400;
  margin-left: 10px;
}

.articles {
  margin-top: 36px;
}

details {
  border-bottom: 1px solid var(--border);
}

summary {
  cursor: pointer;
  padding: 14px 0;
  font-weight: 600;
}

summary::marker,
.articles a {
  color: var(--primary);
}

.articles ul {
  padding: 0 0 12px 20px;
  list-style: none;
}

.articles a {
  display: block;
  padding-block: 8px;
  font-size: 15px;
  overflow-wrap: anywhere;
}

.articles a:hover {
  text-decoration: underline;
}

nav {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  margin-top: 24px;
  gap: 4px 28px;
}

nav a {
  display: flex;
  gap: 6px;
  align-items: center;
  color: var(--muted);
  min-height: 44px;
  font-size: 14px;
}

@media (max-width: 959px) {
  .category {
    padding: 16px;
    gap: 11px;
  }

  .badge {
    width: 42px;
    height: 42px;
  }

  .pulse {
    display: none;
  }
}

@media (max-width: 599px) {
  .hero {
    padding: 38px 16px 34px;
  }

  .hero h1 {
    font-size: clamp(21px, 6.6vw, 30px);
    margin: 12px 0 22px;
  }

  .directory {
    width: calc(100% - 32px);
  }

  h2 {
    font-size: 19px;
    margin-bottom: 14px;
  }

  .categories {
    grid-template-columns: 1fr;
    gap: 12px;
  }

  .category {
    min-height: 88px;
    padding: 14px 12px;
    gap: 9px;
  }

  .badge {
    width: 38px;
    height: 40px;
  }

  strong {
    font-size: 16px;
  }

  nav {
    justify-content: start;
  }
}
</style>
