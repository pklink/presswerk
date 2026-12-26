<script setup>
import {inject} from "vue";

defineProps({status: {type: String, required: true}});
const {t} = inject("client");
const classes = {
    PREORDERED: "badge-warning",
    SHIPPED: "badge-info",
    RECEIVED: "badge-success",
    CANCELLED: "badge-ghost line-through"
};
</script>

<template>
  <span class="badge badge-sm whitespace-nowrap" :class="classes[status]">{{ t(`status.${status}`) }}</span>
</template>
