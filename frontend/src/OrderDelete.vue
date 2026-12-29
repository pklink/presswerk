<script setup>
import {inject} from "vue";
import {useRouter} from "vue-router";
import {orderListLocation} from "./orderListLocation.js";
import ReadState from "./ReadState.vue";
import {useRead} from "./useRead.js";
import {useWrite} from "./useWrite.js";
import WriteErrors from "./WriteErrors.vue";

const props = defineProps({id: {type: String, required: true}});
const router = useRouter();
const {notice, t} = inject("client");
const {data, loading, error, retry} = useRead(`
    query ConfirmDelete($id: ID!) { order(id: $id) { id artist album notes } }
`, () => ({id: props.id}));
const {pending, errors, write} = useWrite("deleted");

async function remove() {
    const deleted = await write("deleteOrder", `
        mutation DeleteOrder($id: ID!) {
            deleteOrder(id: $id) { deleted errors { field code } }
        }
    `, {id: props.id});
    if (deleted) {
        await router.push(orderListLocation.value);
        notice.value = "deleted";
    }
}
</script>

<template>
  <section id="spa-delete-confirmation" class="max-w-2xl space-y-4">
    <h1>{{ t("confirmDelete") }}</h1>
    <ReadState :loading="loading" :failed="!!error" @retry="retry">
      <p v-if="!data.order" id="spa-delete-not-found" role="status">{{ t("error.NOT_FOUND") }}</p>
      <template v-else>
        <div>
          <p class="wrap-anywhere">
            <strong v-if="data.order.artist">{{ data.order.artist }} – </strong>{{ data.order.album }}
          </p>
          <p id="spa-delete-order-id" class="mt-1 wrap-anywhere text-sm text-muted">{{ t("orderId") }}: {{ data.order.id }}</p>
        </div>
        <div v-if="data.order.notes?.trim()">
          <h2 class="font-sans text-sm font-bold">{{ t("notes") }}</h2>
          <p class="wrap-anywhere whitespace-pre-line">{{ data.order.notes }}</p>
        </div>
        <WriteErrors id="spa-delete-errors" :errors="errors" />
        <form id="spa-delete-form" class="flex flex-wrap gap-2" @submit.prevent="remove">
          <button type="submit" class="btn btn-error" :disabled="pending">{{ t("delete") }}</button>
          <RouterLink :to="{name: 'order', params: {id}}" class="btn btn-ghost">{{ t("cancel") }}</RouterLink>
        </form>
      </template>
    </ReadState>
  </section>
</template>
