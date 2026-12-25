<script setup>
import {computed, nextTick, onMounted, provide, ref, shallowRef, watch} from "vue";
import {useRoute, useRouter} from "vue-router";
import {loadClientConfig} from "./graphql.js";
import {messages} from "./messages.js";
import ReadState from "./ReadState.vue";

const route = useRoute();
const router = useRouter();
const main = ref(null);
const config = shallowRef(null);
const notice = ref(null);
const loading = ref(true);
const failed = ref(false);
const selectedLanguage = ref("en");
const t = key => messages[config.value?.language ?? "en"][key] ?? key;
const returnTo = computed(() => router.options.history.createHref(route.fullPath.split("#", 1)[0]));
const legacyPath = computed(() => route.fullPath);

async function load() {
    loading.value = true;
    failed.value = false;
    try {
        config.value = await loadClientConfig();
        selectedLanguage.value = config.value.language;
        document.documentElement.lang = config.value.language;
    } catch {
        failed.value = true;
    } finally {
        loading.value = false;
    }
}

provide("client", {config, load, notice, t});
watch(() => [route.meta.title, config.value], ([title]) => {
    document.title = title ? `${t(title)} · Presswerk` : "Presswerk";
}, {immediate: true});
watch(() => route.path, async () => {
    notice.value = null;
    if (config.value) {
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
      <ReadState :loading="loading" :failed="failed" @retry="load">
        <p v-if="notice" id="spa-page-notice" class="alert alert-success mb-4" role="status">{{ t(notice) }}</p>
        <RouterView v-slot="{Component}">
          <component :is="Component" :key="route.path" />
        </RouterView>
      </ReadState>
    </main>
    <footer class="border-t border-base-300">
      <div class="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-3 px-4 py-4 sm:px-6">
        <a href="https://github.com/pklink/presswerk" class="link text-sm">{{ t("github") }}</a>
        <a :href="legacyPath" class="link text-sm">{{ t("legacyUi") }}</a>
        <form v-if="config" id="spa-locale-form" action="/locale" method="post" class="flex flex-wrap items-center gap-2">
          <input type="hidden" name="_csrf" :value="config.csrfToken">
          <input type="hidden" name="return_to" :value="returnTo">
          <label for="spa-locale" class="text-sm">{{ t("language") }}</label>
          <select id="spa-locale" name="locale" class="select select-sm" v-model="selectedLanguage">
            <option value="en" lang="en">English</option>
            <option value="de" lang="de">Deutsch</option>
          </select>
          <button type="submit" class="btn btn-sm">{{ t("save") }}</button>
        </form>
      </div>
    </footer>
  </div>
</template>
