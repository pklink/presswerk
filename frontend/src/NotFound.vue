<script setup>
import {inject} from "vue";

const {t} = inject("client");
</script>

<template>
  <section id="spa-page-not-found" class="space-y-4">
    <h1 class="text-2xl font-bold">{{ t("pageNotFound") }}</h1>
    <RouterLink to="/" class="link link-hover">{{ t("dashboard") }}</RouterLink>
  </section>
</template>
