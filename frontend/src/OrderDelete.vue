<script setup>
import {inject} from "vue";
import {useRouter} from "vue-router";
import ReadState from "./ReadState.vue";
import {useRead} from "./useRead.js";
import {useWrite} from "./useWrite.js";
import WriteErrors from "./WriteErrors.vue";

const props = defineProps({id: {type: String, required: true}});
const router = useRouter();
const {notice, t} = inject("client");
const {data, loading, error, retry} = useRead(`
    query ConfirmDelete($id: ID!) { order(id: $id) { artist album } }
`, () => ({id: props.id}));
const {pending, errors, write} = useWrite("deleted");

async function remove() {
    const deleted = await write("deleteOrder", `
        mutation DeleteOrder($id: ID!) {
            deleteOrder(id: $id) { deleted errors { field code } }
        }
    `, {id: props.id});
    if (deleted) {
        await router.push({name: "orders"});
        notice.value = "deleted";
    }
}
</script>

<template>
  <section id="spa-delete-confirmation" class="max-w-2xl space-y-4">
    <h1 class="text-2xl font-bold">{{ t("confirmDelete") }}</h1>
    <ReadState :loading="loading" :failed="!!error" @retry="retry">
      <p v-if="!data.order" id="spa-delete-not-found" role="status">{{ t("error.NOT_FOUND") }}</p>
      <template v-else>
        <p class="wrap-anywhere">
          <strong v-if="data.order.artist">{{ data.order.artist }} – </strong>{{ data.order.album }}
        </p>
        <WriteErrors id="spa-delete-errors" :errors="errors" />
        <form id="spa-delete-form" class="flex flex-wrap gap-2" @submit.prevent="remove">
          <button type="submit" class="btn btn-error" :disabled="pending">{{ t("delete") }}</button>
          <RouterLink :to="{name: 'order', params: {id}}" class="btn btn-ghost">{{ t("cancel") }}</RouterLink>
        </form>
      </template>
    </ReadState>
  </section>
</template>
