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
    query ConfirmDelete($id: ID!) { preorder(id: $id) { artist album } }
`, () => ({id: props.id}));
const {pending, errors, write} = useWrite();

async function remove() {
    const preorder = await write("deletePreorder", `
        mutation DeletePreorder($id: ID!) {
            deletePreorder(id: $id) { preorder { id } errors { field code } }
        }
    `, {id: props.id});
    if (preorder) {
        await router.push({name: "preorders"});
        notice.value = "deleted";
    }
}
</script>

<template>
  <section id="spa-delete-confirmation" class="max-w-2xl space-y-4">
    <h1 class="text-2xl font-bold">{{ t("confirmDelete") }}</h1>
    <ReadState :loading="loading" :failed="!!error" @retry="retry">
      <p v-if="!data.preorder" id="spa-delete-not-found" role="status">{{ t("error.NOT_FOUND") }}</p>
      <template v-else>
        <p class="wrap-anywhere">
          <strong v-if="data.preorder.artist">{{ data.preorder.artist }} – </strong>{{ data.preorder.album }}
        </p>
        <WriteErrors id="spa-delete-errors" :errors="errors" />
        <form id="spa-delete-form" class="flex flex-wrap gap-2" @submit.prevent="remove">
          <button type="submit" class="btn btn-error" :disabled="pending">{{ t("delete") }}</button>
          <RouterLink :to="{name: 'preorder', params: {id}}" class="btn btn-ghost">{{ t("cancel") }}</RouterLink>
        </form>
      </template>
    </ReadState>
  </section>
</template>
