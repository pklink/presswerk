<script setup>
import {computed, inject, nextTick, onScopeDispose, ref, watch} from "vue";
import {useRouter} from "vue-router";
import {graphql} from "./graphql.js";
import ReadState from "./ReadState.vue";
import {statuses} from "./statuses.js";
import {useRead} from "./useRead.js";
import {useWrite} from "./useWrite.js";
import WriteErrors from "./WriteErrors.vue";

const props = defineProps({id: String});
const router = useRouter();
const {display, notice, t} = inject("client");
const {pending, errors, write} = useWrite();
const fields = {
    artist: "text", album: "text", shop: "text", orderedAt: "date", releaseDate: "date",
    price: "number", coverUrl: "url", articleUrl: "url", orderUrl: "url", status: "select", notes: "textarea"
};
const suggestions = "preorders(sort: ARTIST) { artist shop }";
const {data, loading, error, retry} = useRead(props.id ? `
    query EditPreorder($id: ID!) {
        preorder(id: $id) { version ${Object.keys(fields).join(" ")} }
        ${suggestions}
    }
` : `query NewPreorder { ${suggestions} }`, () => props.id ? {id: props.id} : undefined);

const initial = ref(null);
const draft = ref(null);
const form = ref(null);
const liveErrors = ref([]);
const detail = computed(() => ({name: "preorder", params: {id: props.id}}));
const stale = computed(() => errors.value.some(error => error.code === "STALE_EDIT"));
const visibleErrors = computed(() => [...errors.value, ...liveErrors.value]);
const fieldErrors = computed(() => {
    const grouped = {};
    for (const error of visibleErrors.value) {
        if (Object.hasOwn(fields, error.field)) {
            (grouped[error.field] ??= []).push(error.code);
        }
    }
    return grouped;
});
const summary = computed(() =>
    visibleErrors.value.filter(error => !Object.hasOwn(fields, error.field) && error.code !== "STALE_EDIT"));
function suggestionsFor(field) {
    return [...new Set(data.value?.preorders.map(record => record[field]).filter(value => value?.trim()))];
}
const artists = computed(() => suggestionsFor("artist"));
const shops = computed(() => suggestionsFor("shop").sort());
let timer;
let validation;

watch(data, result => {
    if (props.id && !result.preorder) {
        return;
    }
    const record = result.preorder ?? {orderedAt: new Date().toISOString().slice(0, 10), status: "PREORDERED"};
    initial.value = Object.fromEntries(Object.keys(fields).map(field => [field, record[field] ?? ""]));
    draft.value = {...initial.value};
});

function input() {
    const entries = Object.entries(draft.value).filter(([field, value]) => !props.id || value !== initial.value[field]);
    return Object.fromEntries(entries.map(([field, value]) => [field, value === "" ? null : value]));
}

function stopValidation() {
    clearTimeout(timer);
    validation?.abort();
}

function validate() {
    stopValidation();
    errors.value = errors.value.filter(error => !Object.hasOwn(fields, error.field));
    const request = new AbortController();
    validation = request;
    timer = setTimeout(async () => {
        try {
            const result = await graphql(`
                query ValidatePreorder($id: ID, $input: PreorderInput!) {
                    validatePreorder(id: $id, input: $input) { field code }
                }
            `, {id: props.id, input: input()}, {signal: request.signal});
            if (!request.signal.aborted) {
                liveErrors.value = result.validatePreorder;
            }
        } catch {
            // Live validation is advisory; the mutation reports authoritative errors.
        }
    }, 200);
}
onScopeDispose(stopValidation);

function fieldType(field, type) {
    const value = initial.value[field];
    if (type === "date" && value && !/^(?!0000)\d{4}-\d{2}-\d{2}$/.test(value)) {
        return "text";
    }
    if (type === "url" && value) {
        try {
            new URL(value);
        } catch {
            return "text";
        }
    }
    return type;
}

function attributes(field) {
    const invalid = !!fieldErrors.value[field]?.length;
    return {
        id: `spa-editor-${field}`, name: field, "aria-invalid": invalid ? "true" : undefined,
        "aria-describedby": invalid ? `spa-editor-${field}-errors` : undefined
    };
}

async function save() {
    if (pending.value || stale.value) {
        return;
    }
    stopValidation();
    liveErrors.value = [];
    const changes = input();
    const preorder = props.id
        ? await write("updatePreorder", `
            mutation UpdatePreorder($id: ID!, $expectedVersion: ID!, $input: PreorderInput!) {
                updatePreorder(id: $id, expectedVersion: $expectedVersion, input: $input) {
                    preorder { id } errors { field code }
                }
            }
        `, {id: props.id, expectedVersion: data.value.preorder.version, input: changes})
        : await write("createPreorder", `
            mutation CreatePreorder($input: PreorderInput!) {
                createPreorder(input: $input) { preorder { id } errors { field code } }
            }
        `, {input: changes});
    if (preorder) {
        await router.push({name: "preorder", params: {id: preorder.id}});
        notice.value = props.id ? "savedChanges" : "saved";
    } else {
        await nextTick();
        form.value?.querySelector('[aria-invalid="true"]')?.focus();
    }
}
</script>

<template>
  <section id="spa-preorder-editor" class="max-w-2xl space-y-4">
    <h1 class="text-2xl font-bold">{{ t(id ? "edit" : "newPreorder") }}</h1>
    <ReadState :loading="loading" :failed="!!error" @retry="retry">
      <p v-if="id && !data.preorder" id="spa-edit-not-found" role="status">{{ t("error.NOT_FOUND") }}</p>
      <form v-else-if="draft" id="spa-editor-form" ref="form" @submit.prevent="save">
        <fieldset :disabled="pending" class="space-y-4" @input="validate">
          <div class="grid gap-4 sm:grid-cols-2">
            <div v-for="(type, field) in fields" :key="field" class="grid content-start gap-1"
                 :class="{'sm:col-span-2': field === 'notes'}">
              <label :for="`spa-editor-${field}`" class="text-sm font-medium">
                {{ t(field) }}{{ field === "album" ? " *" : "" }}{{ field === "price" ? ` (${display.currency})` : "" }}
              </label>
              <select v-if="type === 'select'" v-bind="attributes(field)" v-model="draft[field]"
                      class="select w-full" @input.stop @change="validate">
                <option v-for="status in statuses" :key="status" :value="status">{{ t(`status.${status}`) }}</option>
              </select>
              <textarea v-else-if="type === 'textarea'" v-bind="attributes(field)" v-model="draft[field]"
                        rows="3" class="textarea w-full"></textarea>
              <input v-else v-bind="attributes(field)" :type="fieldType(field, type)" :value="draft[field]"
                     :list="field === 'artist' || field === 'shop' ? `spa-${field}-suggestions` : undefined"
                     :step="field === 'price' ? '0.01' : undefined" :required="field === 'album'"
                     class="input w-full min-w-0" @input="draft[field] = $event.target.value">
              <ul :id="`spa-editor-${field}-errors`" aria-live="polite" class="text-error text-sm">
                <li v-for="(code, index) in fieldErrors[field]" :key="`${code}-${index}`">{{ t(`error.${code}`) }}</li>
              </ul>
            </div>
          </div>
          <datalist id="spa-artist-suggestions">
            <option v-for="artist in artists" :key="artist" :value="artist"></option>
          </datalist>
          <datalist id="spa-shop-suggestions">
            <option v-for="shop in shops" :key="shop" :value="shop"></option>
          </datalist>
          <WriteErrors id="spa-editor-errors" :errors="summary" />
          <div v-if="stale" id="spa-edit-conflict" class="alert alert-error" role="alert">
            <p>{{ t("error.STALE_EDIT") }}</p>
            <RouterLink :to="{name: 'preorder-edit', params: {id}}" target="_blank" rel="noopener" class="link">
              {{ t("openCurrentEdit") }}
            </RouterLink>
          </div>
          <div class="flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary" :disabled="stale">{{ t("save") }}</button>
            <RouterLink :to="id ? detail : {name: 'preorders'}" class="btn btn-ghost">{{ t("cancel") }}</RouterLink>
          </div>
        </fieldset>
      </form>
    </ReadState>
  </section>
</template>
