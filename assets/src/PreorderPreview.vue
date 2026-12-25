<script setup>
import {computed, onMounted, ref} from "vue";
import {graphql, loadClientConfig} from "./graphql.js";

const messages = {
    en: {
        heading: "Preorders", loading: "Loading preorders…", empty: "No preorders yet.",
        failed: "Could not load preorders.", retry: "Try again", legacy: "Back to Presswerk"
    },
    de: {
        heading: "Vorbestellungen", loading: "Vorbestellungen werden geladen…", empty: "Noch keine Vorbestellungen.",
        failed: "Vorbestellungen konnten nicht geladen werden.", retry: "Erneut versuchen", legacy: "Zurück zu Presswerk"
    }
};

const language = ref("en");
const text = computed(() => messages[language.value]);
const records = ref([]);
const loading = ref(true);
const failed = ref(false);

async function load() {
    loading.value = true;
    failed.value = false;
    try {
        const config = await loadClientConfig();
        language.value = config.language;
        document.documentElement.lang = config.language;
        const data = await graphql(config, `
            query Preview($sort: Sort) {
                preorders(sort: $sort) { id artist album }
            }
        `, {sort: "RELEASE_DATE"});
        records.value = data.preorders;
    } catch {
        failed.value = true;
    } finally {
        loading.value = false;
    }
}

onMounted(load);
</script>

<template>
  <header class="border-b border-base-300">
    <div class="mx-auto flex max-w-3xl flex-wrap items-center justify-between gap-3 p-4 sm:px-6">
      <span class="inline-flex items-center gap-2 text-xl font-bold">
        <span class="vinyl size-7 rounded-full" aria-hidden="true"></span>
        Presswerk
      </span>
      <a href="/" class="btn btn-ghost btn-sm">
        <span class="hero-arrow-left-micro" aria-hidden="true"></span>
        {{ text.legacy }}
      </a>
    </div>
  </header>
  <main id="preorder-preview" class="mx-auto max-w-3xl space-y-4 p-4 sm:p-6">
    <h1 class="text-2xl font-bold">{{ text.heading }}</h1>
    <p v-if="loading" role="status">{{ text.loading }}</p>
    <div v-else-if="failed" class="alert alert-error">
      <p role="alert">{{ text.failed }}</p>
      <button type="button" class="btn btn-sm" @click="load">{{ text.retry }}</button>
    </div>
    <p v-else-if="!records.length" class="text-base-content/70">{{ text.empty }}</p>
    <ul v-else class="divide-y divide-base-300 rounded-box border border-base-300 bg-base-200">
      <li v-for="record in records" :key="record.id" class="wrap-anywhere p-3">
        <span class="font-semibold">{{ record.album }}</span>
        <span v-if="record.artist" class="block text-sm text-base-content/70">{{ record.artist }}</span>
      </li>
    </ul>
  </main>
</template>
