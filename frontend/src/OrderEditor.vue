<script setup>
import {computed, inject, nextTick, onScopeDispose, ref, watch} from "vue";
import {useRouter} from "vue-router";
import {graphql} from "./graphql.js";
import {orderListLocation} from "./orderListLocation.js";
import ReadState from "./ReadState.vue";
import {statuses} from "./statuses.js";
import {useRead} from "./useRead.js";
import {useWrite} from "./useWrite.js";
import WriteErrors from "./WriteErrors.vue";

const props = defineProps({id: String});
const router = useRouter();
const {display, notice, t} = inject("client");
const {pending, errors, write} = useWrite();
const selectOptions = {
    format: ["VINYL", "CD", "SACD", "CASSETTE", "MINIDISC"],
    status: statuses
};
const fields = {
    artist: "text", album: "text", format: "select", shop: "text", orderedAt: "date", releaseDate: "date",
    price: "number", coverUrl: "url", articleUrl: "url", orderUrl: "url",
    status: "select", preorder: "checkbox", notes: "textarea"
};
const fieldGroups = {
    album: ["artist", "album", "format", "releaseDate", "coverUrl"],
    orderData: ["shop", "orderedAt", "price", "status", "preorder"],
    linksAndNotes: ["articleUrl", "orderUrl", "notes"]
};
const suggestions = "orders(sort: ARTIST) { artist shop }";
const {data, loading, error, retry} = useRead(props.id ? `
    query EditOrder($id: ID!) {
        order(id: $id) { version ${Object.keys(fields).join(" ")} }
        ${suggestions}
    }
` : `query NewOrder { ${suggestions} }`, () => props.id ? {id: props.id} : undefined);

const initial = ref(null);
const draft = ref(null);
const form = ref(null);
const liveErrors = ref([]);
const detail = computed(() => ({name: "order", params: {id: props.id}}));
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
    return [...new Set(data.value?.orders.map(record => record[field]).filter(value => value?.trim()))];
}
const artists = computed(() => suggestionsFor("artist"));
const shops = computed(() => suggestionsFor("shop").sort());
let timer;
let validation;

watch(data, result => {
    if (props.id && !result.order) {
        return;
    }
    const record = result.order ?? {
        orderedAt: new Date().toISOString().slice(0, 10), status: "ORDERED", preorder: false, format: "VINYL"
    };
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
                query ValidateOrder($id: ID, $input: OrderInput!) {
                    validateOrder(id: $id, input: $input) { field code }
                }
            `, {id: props.id, input: input()}, {signal: request.signal});
            if (!request.signal.aborted) {
                liveErrors.value = result.validateOrder;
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
    const order = props.id
        ? await write("updateOrder", `
            mutation UpdateOrder($id: ID!, $expectedVersion: ID!, $input: OrderInput!) {
                updateOrder(id: $id, expectedVersion: $expectedVersion, input: $input) {
                    order { id } errors { field code }
                }
            }
        `, {id: props.id, expectedVersion: data.value.order.version, input: changes})
        : await write("createOrder", `
            mutation CreateOrder($input: OrderInput!) {
                createOrder(input: $input) { order { id } errors { field code } }
            }
        `, {input: changes});
    if (order) {
        await router.push({name: "order", params: {id: order.id}});
        notice.value = props.id ? "savedChanges" : "saved";
    } else {
        await nextTick();
        form.value?.querySelector('[aria-invalid="true"]')?.focus();
    }
}
</script>

<template>
  <section id="spa-order-editor" class="grid max-w-3xl gap-5">
    <h1>{{ t(id ? "edit" : "newOrder") }}</h1>
    <ReadState :loading="loading" :failed="!!error" @retry="retry">
      <p v-if="id && !data.order" id="spa-edit-not-found" role="status">{{ t("error.NOT_FOUND") }}</p>
      <form v-else-if="draft" id="spa-editor-form" ref="form" @submit.prevent="save">
        <fieldset :disabled="pending" class="space-y-4" @input="validate">
          <section v-for="(groupFields, group) in fieldGroups" :key="group"
                   :aria-labelledby="`spa-editor-group-${group}`"
                   class="grid gap-4 rounded-box border border-base-300 bg-base-100 p-4 sm:p-5">
            <h2 :id="`spa-editor-group-${group}`" class="text-xl">{{ t(group) }}</h2>
            <div class="grid gap-4 sm:grid-cols-2">
              <div v-for="field in groupFields" :key="field" class="min-w-0"
                   :class="{
                     'grid content-start gap-1': field !== 'preorder',
                     'flex flex-wrap items-center gap-x-2 gap-y-1 sm:self-end': field === 'preorder',
                     'sm:col-span-2': field === 'notes' || field === 'price'
                   }">
                <label :for="`spa-editor-${field}`" class="text-sm font-medium"
                       :class="{'inline-flex min-h-11 cursor-pointer items-center': field === 'preorder'}">
                  {{ t(field) }}{{ field === "album" ? " *" : "" }}{{ field === "price" ? ` (${display.currency})` : "" }}
                </label>
                <select v-if="fields[field] === 'select'" v-bind="attributes(field)" v-model="draft[field]"
                        class="select w-full" @input.stop @change="validate">
                   <option v-for="option in selectOptions[field]" :key="option" :value="option">
                     {{ t(`${field}.${option}`) }}
                   </option>
                </select>
                <textarea v-else-if="fields[field] === 'textarea'" v-bind="attributes(field)" v-model="draft[field]"
                          rows="3" class="textarea w-full"></textarea>
                <input v-else-if="fields[field] === 'checkbox'" v-bind="attributes(field)" v-model="draft[field]"
                       type="checkbox" class="checkbox -order-1" @input.stop @change="validate">
                <input v-else v-bind="attributes(field)" :type="fieldType(field, fields[field])" :value="draft[field]"
                       :list="field === 'artist' || field === 'shop' ? `spa-${field}-suggestions` : undefined"
                       :step="field === 'price' ? '0.01' : undefined" :required="field === 'album'"
                       class="input w-full min-w-0" :class="{'sm:w-[calc(50%-0.5rem)]': field === 'price'}"
                       @input="draft[field] = $event.target.value">
                <ul :id="`spa-editor-${field}-errors`" aria-live="polite" class="text-error text-sm"
                    :class="{'basis-full empty:hidden': field === 'preorder'}">
                  <li v-for="(code, index) in fieldErrors[field]" :key="`${code}-${index}`">{{ t(`error.${code}`) }}</li>
                </ul>
              </div>
            </div>
          </section>
          <datalist id="spa-artist-suggestions">
            <option v-for="artist in artists" :key="artist" :value="artist"></option>
          </datalist>
          <datalist id="spa-shop-suggestions">
            <option v-for="shop in shops" :key="shop" :value="shop"></option>
          </datalist>
          <WriteErrors id="spa-editor-errors" :errors="summary" />
          <div v-if="stale" id="spa-edit-conflict" class="alert alert-error" role="alert">
            <p>{{ t("error.STALE_EDIT") }}</p>
            <RouterLink :to="{name: 'order-edit', params: {id}}" target="_blank" rel="noopener" class="link">
              {{ t("openCurrentEdit") }}
            </RouterLink>
          </div>
          <div class="flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary" :disabled="stale">{{ t("save") }}</button>
            <RouterLink :to="id ? detail : orderListLocation" class="btn btn-ghost">{{ t("cancel") }}</RouterLink>
          </div>
        </fieldset>
      </form>
    </ReadState>
  </section>
</template>
