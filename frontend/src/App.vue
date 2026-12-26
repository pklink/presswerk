<script setup>
import {nextTick, onMounted, provide, ref, shallowRef, watch} from "vue";
import {useRoute} from "vue-router";
import {loadClientConfig} from "./graphql.js";
import {messages} from "./messages.js";
import ReadState from "./ReadState.vue";

const route = useRoute();
const main = ref(null);
const ready = ref(false);
const display = shallowRef({language: "en", currency: ""});
const notice = ref(null);
const loading = ref(true);
const failed = ref(false);
const t = key => messages[display.value.language][key] ?? key;
const version = import.meta.env.PRESSWERK_VERSION;
const languageKey = "presswerk.language";

function changeLanguage(event) {
    const language = event.target.value;
    display.value = {...display.value, language};
    try {
        localStorage.setItem(languageKey, language);
    } catch {
        // The current page can still switch languages if storage is blocked.
    }
}

function preferredLanguage(languages) {
    try {
        const stored = localStorage.getItem(languageKey);
        if (Object.hasOwn(messages, stored)) {
            return stored;
        }
    } catch {
        // Use the installation default if storage is blocked.
    }
    return languages?.find(language => Object.hasOwn(messages, language)) ?? "en";
}

async function load() {
    loading.value = true;
    failed.value = false;
    try {
        const {preferredLanguages, currency} = await loadClientConfig();
        display.value = {language: preferredLanguage(preferredLanguages), currency};
        ready.value = true;
    } catch {
        failed.value = true;
    } finally {
        loading.value = false;
    }
}

provide("client", {display, notice, t});
watch(() => [route.meta.title, display.value], ([title]) => {
    document.title = title ? `${t(title)} · Presswerk` : "Presswerk";
    document.documentElement.lang = display.value.language;
}, {immediate: true});
watch(() => route.path, async () => {
    notice.value = null;
    if (ready.value) {
        await nextTick();
        main.value?.focus();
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
        </nav>
      </div>
    </header>
    <main id="spa-main" ref="main" tabindex="-1" class="mx-auto w-full max-w-5xl flex-1 p-4 sm:p-6">
      <ReadState :loading="loading && route.name !== 'not-found'" :failed="failed && route.name !== 'not-found'" @retry="load">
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
        <div v-if="ready" class="flex flex-wrap items-center gap-2">
          <label for="spa-locale" class="text-sm">{{ t("language") }}</label>
          <select id="spa-locale" class="select select-sm" :value="display.language"
                  @change="changeLanguage">
            <option value="en" lang="en">English</option>
            <option value="de" lang="de">Deutsch</option>
          </select>
        </div>
      </div>
    </footer>
  </div>
</template>
