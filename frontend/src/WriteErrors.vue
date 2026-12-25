<script setup>
import {inject} from "vue";

defineProps({errors: {type: Array, required: true}});
const {t} = inject("client");
</script>

<template>
  <ul v-if="errors.length" class="alert alert-error" role="alert">
    <li v-for="({code, field}, index) in errors" :key="`${field}-${code}-${index}`">{{ t(`error.${code}`) }}</li>
  </ul>
</template>
