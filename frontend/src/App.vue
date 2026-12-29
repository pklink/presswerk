<script setup>
import {computed, nextTick, onMounted, provide, ref, shallowRef, watch} from "vue";
import {selectTheme, theme, themes} from "./theme.js";
import {useRoute} from "vue-router";
import {loadClientConfig} from "./graphql.js";
import {messages} from "./messages.js";
import {orderListLocation} from "./orderListLocation.js";
import logoForest from "./assets/presswerk/logos/logo-horizontal-forest.svg";
import logoPaper from "./assets/presswerk/logos/logo-horizontal-paper.svg";
import ReadState from "./ReadState.vue";
import {useWrite} from "./useWrite.js";

const mobileMenu = ref(null);
const route = useRoute();
const navigation = [
    {name: "dashboard", icon: "hero-chart-bar-micro"},
    {name: "orders", icon: "hero-musical-note-micro"},
    {name: "settings", icon: "hero-cog-6-tooth-micro"}
];
const main = ref(null);
const ready = ref(false);
const display = shallowRef({language: "en", currency: ""});
const availableCurrencies = shallowRef([]);
const notice = ref(null);
const loading = ref(true);
const failed = ref(false);
const needsConfig = computed(() => route.name !== "not-found" && (!ready.value || route.name === "settings"));
const t = key => messages[display.value.language][key] ?? key;
const version = import.meta.env.PRESSWERK_VERSION;
const {pending: settingsPending, errors: settingsErrors, write: writeSettings} = useWrite("clientConfig");

async function saveSettings(input) {
    const config = await writeSettings("saveClientConfig", `
        mutation SaveClientConfig($input: ClientConfigInput!) {
            saveClientConfig(input: $input) {
                clientConfig { preferredLanguages currency languageVersion currencyVersion }
                errors { field code }
            }
        }
    `, {input});
    if (!config) {
        return false;
    }
    display.value = preferredDisplay(config);
    if (route.name === "settings") {
        notice.value = "settingsSaved";
    }
    return true;
}

function preferredDisplay({preferredLanguages, currency, languageVersion, currencyVersion}) {
    const language = preferredLanguages?.find(language => Object.hasOwn(messages, language)) ?? "en";
    return {language, currency, languageVersion, currencyVersion};
}

async function load() {
    const previousDisplay = display.value;
    loading.value = true;
    failed.value = false;
    try {
        const config = await loadClientConfig();
        // A save that finished during this request has already supplied the latest settings.
        if (display.value === previousDisplay) {
            display.value = preferredDisplay(config);
        }
        availableCurrencies.value = config.availableCurrencies;
        ready.value = true;
    } catch {
        failed.value = true;
    } finally {
        loading.value = false;
    }
}

provide("client", {display, availableCurrencies, notice, t, settingsPending, settingsErrors, saveSettings});
watch(() => [route.meta.title, display.value], ([title]) => {
    document.title = title ? `${t(title)} · Presswerk` : "Presswerk";
    document.documentElement.lang = display.value.language;
}, {immediate: true});
watch(() => route.path, async path => {
    mobileMenu.value?.hidePopover();
    notice.value = null;
    if (ready.value) {
        if (route.name === "settings" && !loading.value) {
            await load();
        }
        await nextTick();
        if (route.path === path) {
            main.value?.focus({preventScroll: true});
        }
    }
});
watch(notice, (message, _, onCleanup) => {
    if (!message) return;

    const timer = window.setTimeout(() => {
        notice.value = null;
    }, 5000);
    onCleanup(() => window.clearTimeout(timer));
});
onMounted(load);
</script>

<template>
  <div class="archive-shell">
    <header class="archive-sidebar">
      <div class="archive-header-row">
        <RouterLink :to="{name: 'dashboard'}" class="archive-brand">
          <img :src="logoForest" alt="Presswerk" class="brand-logo-forest">
          <img :src="logoPaper" alt="Presswerk" class="brand-logo-paper">
        </RouterLink>
        <button type="button" class="btn btn-ghost archive-menu-toggle" popovertarget="spa-mobile-menu"
                :aria-label="t('appMenu')">
          <span class="hero-cog-6-tooth-micro" aria-hidden="true"></span>
        </button>
      </div>
      <section id="spa-mobile-menu" ref="mobileMenu" popover class="archive-mobile-menu" :aria-label="t('appMenu')">
        <RouterLink :to="{name: 'settings'}" class="archive-menu-link" @click="mobileMenu.hidePopover()">
          <span class="hero-cog-6-tooth-micro" aria-hidden="true"></span>
          {{ t("settings") }}
        </RouterLink>
        <div class="grid gap-1 border-y border-base-300 p-3">
          <label for="spa-mobile-theme" class="text-sm font-bold">{{ t("theme") }}</label>
          <select id="spa-mobile-theme" class="select w-full" :value="theme" @change="selectTheme($event.target.value)">
            <option v-for="option in themes" :key="option" :value="option">{{ t(`theme.${option}`) }}</option>
          </select>
        </div>
        <a href="https://github.com/pklink/presswerk" class="archive-menu-link link">{{ t("github") }}</a>
        <p class="px-3 pb-2 text-sm text-muted">{{ t("version") }} {{ version }}</p>
      </section>
    </header>
    <main id="spa-main" ref="main" tabindex="-1" class="mx-auto w-full max-w-6xl px-4 py-6 sm:px-8 sm:py-10">
      <ReadState :loading="loading && needsConfig" :failed="failed && needsConfig" @retry="load">
        <RouterView v-slot="{Component}">
          <component :is="Component" :key="route.path" />
        </RouterView>
      </ReadState>
    </main>
    <div class="archive-notice" role="status" aria-atomic="true">
      <p v-if="notice" id="spa-page-notice" class="alert alert-success w-fit gap-2 px-3 py-2 text-sm">
        <span class="hero-check-circle-micro shrink-0" aria-hidden="true"></span>
        {{ t(notice) }}
      </p>
    </div>
    <footer class="archive-footer border-t border-base-300 text-muted">
      <div class="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-4 py-4 sm:px-8">
        <div class="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
          <a href="https://github.com/pklink/presswerk" class="link">{{ t("github") }}</a>
          <span id="spa-version">{{ t("version") }} {{ version }}</span>
        </div>
      </div>
    </footer>
    <nav id="spa-navigation" class="archive-nav" :aria-label="t('navigation')">
      <RouterLink v-for="item in navigation" :key="item.name" :to="item.name === 'orders' ? orderListLocation : {name: item.name}" class="archive-nav-link"
                  :class="{'archive-nav-desktop': item.name === 'settings', 'archive-nav-current': item.name === 'orders' && route.path.startsWith('/orders/')}">
        <span :class="item.icon" aria-hidden="true"></span>
        {{ t(item.name) }}
      </RouterLink>
    </nav>
  </div>
</template>
