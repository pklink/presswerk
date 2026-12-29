<script setup>
import {inject} from "vue";

defineProps({status: {type: String, required: true}, preorder: Boolean, preorderId: String});
const {t} = inject("client");
const classes = {
    ORDERED: "badge-warning",
    SHIPPED: "badge-info",
    RECEIVED: "badge-success",
    CANCELLED: "badge-ghost line-through"
};
</script>

<template>
  <span class="inline-flex flex-wrap items-center gap-1">
    <span class="badge badge-sm whitespace-nowrap" :class="classes[status]">{{ t(`status.${status}`) }}</span>
    <span v-if="preorder" :id="preorderId" class="badge badge-sm badge-outline">{{ t("preorder") }}</span>
  </span>
</template>
