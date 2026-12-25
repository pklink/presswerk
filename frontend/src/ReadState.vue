<script setup>
import {inject} from "vue";

defineProps({loading: Boolean, failed: Boolean});
defineEmits(["retry"]);
const {t} = inject("client");
</script>

<template>
  <p v-if="loading" role="status">{{ t("loading") }}</p>
  <div v-else-if="failed" class="alert alert-error">
    <p role="alert">{{ t("readError") }}</p>
    <button type="button" class="btn btn-sm" @click="$emit('retry')">{{ t("retry") }}</button>
  </div>
  <slot v-else />
</template>
