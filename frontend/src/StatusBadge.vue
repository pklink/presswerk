<script setup>
import {inject} from "vue";

defineProps({status: {type: String, required: true}, preorder: Boolean, preorderId: String});
const {t} = inject("client");
</script>

<template>
  <span class="inline-flex flex-wrap items-center gap-1">
    <span class="badge badge-sm order-badge whitespace-nowrap" :class="`order-badge-${status.toLowerCase()}`">{{ t(`status.${status}`) }}</span>
    <span v-if="preorder" :id="preorderId" class="badge badge-sm order-badge order-badge-preorder">{{ t("preorder") }}</span>
  </span>
</template>
