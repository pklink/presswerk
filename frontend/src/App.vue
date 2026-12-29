<script setup>
import {computed, nextTick, onMounted, provide, ref, shallowRef, watch} from "vue";
import {useRoute} from "vue-router";
import {loadClientConfig} from "./graphql.js";
import {messages} from "./messages.js";
import logoForest from "./assets/presswerk/logos/logo-horizontal-forest.svg";
import logoPaper from "./assets/presswerk/logos/logo-horizontal-paper.svg";
import ReadState from "./ReadState.vue";
import {useWrite} from "./useWrite.js";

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
    notice.value = null;
    if (ready.value) {
        if (route.name === "settings" && !loading.value) {
            await load();
        }
        await nextTick();
        if (route.path === path) {
            main.value?.focus();
        }
    }
});
onMounted(load);
</script>

<template>
  <div class="flex min-h-dvh flex-col">
    <header class="border-b border-base-300 bg-base-100">
      <div class="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-4 px-4 py-4 sm:px-6">
        <RouterLink :to="{name: 'dashboard'}" class="inline-flex items-center py-1">
          <img :src="logoForest" alt="Presswerk" class="brand-logo-forest w-44">
          <img :src="logoPaper" alt="Presswerk" class="brand-logo-paper w-44">
        </RouterLink>
        <nav class="archive-nav flex flex-wrap gap-1" :aria-label="t('navigation')">
          <RouterLink v-for="item in navigation" :key="item.name" :to="{name: item.name}" class="btn btn-ghost px-2 sm:px-4"
                      :class="{'btn-active': item.name === 'orders' && route.path.startsWith('/orders/')}">
            <span :class="item.icon" aria-hidden="true"></span>
            {{ t(item.name) }}
          </RouterLink>
        </nav>
      </div>
    </header>
    <main id="spa-main" ref="main" tabindex="-1" class="mx-auto w-full max-w-5xl flex-1 px-4 py-6 sm:px-6 sm:py-8">
      <ReadState :loading="loading && needsConfig" :failed="failed && needsConfig" @retry="load">
        <p v-if="notice" id="spa-page-notice" class="alert alert-success mb-4" role="status">{{ t(notice) }}</p>
        <RouterView v-slot="{Component}">
          <component :is="Component" :key="route.path" />
        </RouterView>
      </ReadState>
    </main>
    <footer class="border-t border-base-300 bg-base-100 text-muted">
      <div class="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-3 px-4 py-4 sm:px-6">
        <div class="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
          <a href="https://github.com/pklink/presswerk" class="link">{{ t("github") }}</a>
          <span id="spa-version">{{ t("version") }} {{ version }}</span>
        </div>
      </div>
    </footer>
  </div>
</template>
