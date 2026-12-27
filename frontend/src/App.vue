<script setup>
import {computed, nextTick, onMounted, provide, ref, shallowRef, watch} from "vue";
import {useRoute} from "vue-router";
import {loadClientConfig} from "./graphql.js";
import {messages} from "./messages.js";
import ReadState from "./ReadState.vue";
import {useWrite} from "./useWrite.js";

const route = useRoute();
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
    <header class="border-b border-base-300">
      <div class="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-3 px-4 py-4 sm:px-6">
        <RouterLink to="/" class="inline-flex items-center gap-2 text-xl font-bold">
          <span class="vinyl size-7 rounded-full" aria-hidden="true"></span>
          Presswerk
        </RouterLink>
        <nav class="flex flex-wrap gap-2" :aria-label="t('navigation')">
          <RouterLink to="/" class="btn btn-ghost btn-sm">
            <span class="hero-chart-bar-micro" aria-hidden="true"></span>
            {{ t("dashboard") }}
          </RouterLink>
          <RouterLink to="/preorders" class="btn btn-ghost btn-sm"
                      :class="{'btn-active': route.path.startsWith('/preorders/')}">
            <span class="hero-musical-note-micro" aria-hidden="true"></span>
            {{ t("preorders") }}
          </RouterLink>
          <RouterLink to="/settings" class="btn btn-ghost btn-sm">
            <span class="hero-cog-6-tooth-micro" aria-hidden="true"></span>
            {{ t("settings") }}
          </RouterLink>
        </nav>
      </div>
    </header>
    <main id="spa-main" ref="main" tabindex="-1" class="mx-auto w-full max-w-5xl flex-1 p-4 sm:p-6">
      <ReadState :loading="loading && needsConfig" :failed="failed && needsConfig" @retry="load">
        <p v-if="notice" id="spa-page-notice" class="alert alert-success mb-4" role="status">{{ t(notice) }}</p>
        <RouterView v-slot="{Component}">
          <component :is="Component" :key="route.path" />
        </RouterView>
      </ReadState>
    </main>
    <footer class="border-t border-base-300">
      <div class="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-3 px-4 py-4 sm:px-6">
        <div class="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
          <a href="https://github.com/pklink/presswerk" class="link">{{ t("github") }}</a>
          <span id="spa-version">{{ t("version") }} {{ version }}</span>
        </div>
      </div>
    </footer>
  </div>
</template>
