<script setup>
import {computed, inject, onScopeDispose, ref, watch, watchPostEffect} from "vue";
import {useRoute, useRouter} from "vue-router";
import {formatDate} from "./format.js";
import {renderedListRoute} from "./listScroll.js";
import ReadState from "./ReadState.vue";
import {statuses} from "./statuses.js";
import StatusBadge from "./StatusBadge.vue";
import {useRead} from "./useRead.js";

const route = useRoute();
const router = useRouter();
const {display, t} = inject("client");
const defaultStatuses = ["ORDERED", "SHIPPED"];
const kinds = ["", "preorder", "regular"];

function first(value) {
    return (Array.isArray(value) ? value[0] : value) ?? "";
}

const filters = computed(() => {
    const requestedStatuses = [route.query.status].flat().map(status => status?.toUpperCase());
    const kind = first(route.query.kind);
    return {
        q: first(route.query.q),
        selection: statuses.filter(status => requestedStatuses.includes(status)),
        kind: kinds.includes(kind) ? kind : "",
        sort: first(route.query.sort) === "artist" ? "artist" : "release_date"
    };
});
const selectedStatuses = computed({
    get: () => filters.value.selection.length ? filters.value.selection : defaultStatuses,
    set: selection => applyFilters({selection})
});
const search = ref(filters.value.q);
let timer;

watch(() => route.query, () => {
    clearTimeout(timer);
    search.value = filters.value.q;
});
onScopeDispose(() => clearTimeout(timer));

function applyFilters({selection = filters.value.selection, kind = filters.value.kind,
    sort = filters.value.sort, replace = false} = {}) {
    clearTimeout(timer);
    const query = {};
    if (search.value) query.q = search.value;
    if (selection.length) query.status = selection.map(status => status.toLowerCase());
    if (kind) query.kind = kind;
    if (sort === "artist") query.sort = sort;
    return router.push({name: "orders", query, replace});
}

function liveSearch() {
    clearTimeout(timer);
    timer = setTimeout(() => applyFilters({replace: true}), 200);
}

const {data, loading, error, retry} = useRead(`
    query OrderList($q: String, $sort: Sort) {
        orders(q: $q, sort: $sort) { id artist album shop releaseDate status preorder }
    }
`, () => ({
    q: filters.value.q,
    sort: filters.value.sort.toUpperCase()
}));
const matchingOrders = computed(() => {
    const {kind} = filters.value;
    return data.value?.orders.filter(record => selectedStatuses.value.includes(record.status)
        && (!kind || record.preorder === (kind === "preorder"))) ?? [];
});

watchPostEffect(() => {
    if (!loading.value && !error.value) renderedListRoute.value = router.currentRoute.value;
});
</script>

<template>
  <section id="spa-order-list" class="space-y-4">
    <div class="flex items-center justify-between gap-3">
      <h1>{{ t("orders") }}</h1>
      <RouterLink :to="{name: 'order-new'}" class="btn btn-primary btn-sm">
        <span class="hero-plus-micro" aria-hidden="true"></span>{{ t("new") }}
      </RouterLink>
    </div>
    <form id="spa-filter-form" class="grid gap-3 md:grid-cols-[minmax(0,1fr)_auto_auto_auto_auto]"
          @submit.prevent="applyFilters()">
      <input id="spa-q" v-model="search" name="q" type="search" class="input w-full" :aria-label="t('search')"
             :placeholder="t('searchPlaceholder')" @input="liveSearch">
      <button type="button" popovertarget="spa-status-filter" class="btn w-full">
        {{ t("status") }} ({{ selectedStatuses.length }})
        <span class="hero-chevron-down-micro" aria-hidden="true"></span>
      </button>
      <fieldset id="spa-status-filter" popover
                class="rounded-box border border-base-300 bg-base-100 p-2 text-base-content shadow-lg
                       [position-area:block-end_span-inline-end] supports-[position-area:block-end]:m-0">
        <legend class="sr-only">{{ t("status") }}</legend>
        <label v-for="status in statuses" :key="status" class="flex min-h-10 items-center gap-2 px-2 text-sm">
          <input v-model="selectedStatuses" type="checkbox" name="status" :value="status" class="checkbox checkbox-sm">
          {{ t(`status.${status}`) }}
        </label>
      </fieldset>
      <select id="spa-order-kind" name="kind" class="select w-full" :aria-label="t('orderKind')" :value="filters.kind"
              @change="applyFilters({kind: $event.target.value})">
        <option v-for="kind in kinds" :key="kind" :value="kind">{{ t(`kind.${kind || 'all'}`) }}</option>
      </select>
      <select id="spa-sort" name="sort" class="select w-full" :aria-label="t('sort')" :value="filters.sort"
              @change="applyFilters({sort: $event.target.value})">
        <option value="release_date">{{ t("byDate") }}</option>
        <option value="artist">{{ t("byArtist") }}</option>
      </select>
      <button class="btn btn-primary" type="submit">{{ t("search") }}</button>
    </form>
    <ReadState :loading="loading" :failed="!!error" @retry="retry">
      <p v-if="!matchingOrders.length" id="spa-orders-empty" role="status"
         class="rounded-box border border-dashed border-base-300 p-8 text-center text-muted">
        {{ t("noOrders") }}
      </p>
      <div v-else class="rounded-box border border-base-300 bg-base-100">
        <table id="spa-order-results" class="table archive-order-table block w-full sm:table">
          <thead class="sr-only sm:not-sr-only sm:bg-base-200 sm:text-muted">
            <tr>
              <th v-for="field in ['artist', 'album', 'shop', 'release', 'status']" :key="field" scope="col">
                {{ t(field) }}
              </th>
            </tr>
          </thead>
          <tbody class="block sm:table-row-group">
            <tr v-for="record in matchingOrders" :id="`spa-order-${record.id}`" :key="record.id"
                class="relative grid hover:bg-base-200 focus-within:bg-base-200 grid-cols-[minmax(0,1fr)_auto] gap-x-3 gap-y-1 p-4 sm:table-row sm:p-0">
              <td class="order-1 min-w-0 wrap-anywhere p-0 sm:p-3"
                  :class="{'hidden sm:table-cell': !record.artist}">{{ record.artist }}</td>
              <td class="min-w-0 wrap-anywhere p-0 font-medium sm:p-3"
                  :class="record.artist ? 'order-3 col-span-2' : 'order-1'">
                <RouterLink :to="{name: 'order', params: {id: record.id}}" class="link after:absolute after:inset-0">
                  {{ record.album }}
                </RouterLink>
              </td>
              <td class="hidden wrap-anywhere sm:table-cell">{{ record.shop }}</td>
              <td class="order-4 col-span-2 p-0 text-sm sm:p-3">
                <span class="sm:hidden">{{ t("release") }}: </span>{{ formatDate(record.releaseDate, display.language) }}
              </td>
              <td class="order-2 p-0 sm:p-3">
                <StatusBadge :status="record.status" :preorder="record.preorder" :preorder-id="`spa-order-${record.id}-preorder`" />
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </ReadState>
  </section>
</template>
