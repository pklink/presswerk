<script setup>
import {computed, inject, onScopeDispose, ref, watch, watchPostEffect} from "vue";
import {useRoute, useRouter} from "vue-router";
import {formatDate, webUrl} from "./format.js";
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
const hasCustomStatuses = computed(() => {
    const selection = selectedStatuses.value;
    return selection.length !== defaultStatuses.length
        || !defaultStatuses.every(status => selection.includes(status));
});
const activeFilterCount = computed(() =>
    (hasCustomStatuses.value ? selectedStatuses.value.length : 0) + Number(!!filters.value.kind));
const search = ref(filters.value.q);
const filterMenu = ref(null);
const canResetFilters = computed(() => {
    const {q, sort} = filters.value;
    return !!(q || search.value || activeFilterCount.value) || sort !== "release_date";
});
const failedCovers = ref(new Map());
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

function resetFilters() {
    filterMenu.value?.hidePopover();
    search.value = "";
    return applyFilters({selection: [], kind: "", sort: "release_date"});
}

const {data, loading, error, retry} = useRead(`
    query OrderList($q: String, $sort: Sort) {
        orders(q: $q, sort: $sort) { id artist album format coverUrl shop releaseDate status preorder }
    }
`, () => ({
    q: filters.value.q,
    sort: filters.value.sort.toUpperCase()
}));
const matchingOrders = computed(() => {
    const {kind} = filters.value;
    return data.value?.orders.filter(record => selectedStatuses.value.includes(record.status)
        && (!kind || record.preorder === (kind === "preorder")))
        .map(record => ({...record, cover: webUrl(record.coverUrl)})) ?? [];
});

watchPostEffect(() => {
    if (!loading.value && !error.value) renderedListRoute.value = router.currentRoute.value;
});
</script>

<template>
  <section id="spa-order-list" class="space-y-4">
    <form id="spa-filter-form"
          class="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-2 lg:gap-y-4"
          @submit.prevent="applyFilters()">
      <h1 class="sr-only lg:not-sr-only lg:col-start-1 lg:row-start-1">{{ t("orders") }}</h1>
      <input id="spa-q" v-model="search" name="q" type="search"
             class="input col-span-2 col-start-1 row-start-1 w-full min-w-0 lg:col-span-1 lg:row-start-2"
             :aria-label="t('search')" :placeholder="t('searchPlaceholder')" @input="liveSearch">
      <button type="button" popovertarget="spa-status-filter"
              class="btn col-start-1 row-start-2 justify-self-start lg:col-start-2 lg:justify-self-end">
        {{ t("filters") }}{{ activeFilterCount ? ` (${activeFilterCount})` : "" }}
        <span class="hero-chevron-down-micro" aria-hidden="true"></span>
      </button>
      <fieldset id="spa-status-filter" ref="filterMenu" popover
                class="w-56 max-w-[calc(100vw-2rem)] rounded-box border border-base-300 bg-base-100 p-3 text-base-content shadow-lg
                       [position-area:block-end_span-inline-end] supports-[position-area:block-end]:m-0
                       lg:[position-area:block-end_span-inline-start]">
        <legend class="sr-only">{{ t("filters") }}</legend>
        <p class="px-2 text-sm font-bold">{{ t("status") }}</p>
        <label v-for="status in statuses" :key="status" class="flex min-h-10 items-center gap-2 px-2 text-sm">
          <input v-model="selectedStatuses" type="checkbox" name="status" :value="status" class="checkbox checkbox-sm">
          {{ t(`status.${status}`) }}
        </label>
        <label for="spa-order-kind" class="mt-2 block text-sm font-bold">{{ t("orderKind") }}</label>
        <select id="spa-order-kind" name="kind" class="select mt-1 w-full" :value="filters.kind"
                @change="applyFilters({kind: $event.target.value})">
          <option v-for="kind in kinds" :key="kind" :value="kind">{{ t(`kind.${kind || 'all'}`) }}</option>
        </select>
        <label for="spa-sort" class="mt-2 block text-sm font-bold">{{ t("sort") }}</label>
        <select id="spa-sort" name="sort" class="select mt-1 w-full" :value="filters.sort"
                @change="applyFilters({sort: $event.target.value})">
          <option value="release_date">{{ t("byDate") }}</option>
          <option value="artist">{{ t("byArtist") }}</option>
        </select>
        <button type="button" class="btn btn-ghost mt-2 w-full" :disabled="!canResetFilters"
                @click="resetFilters">
          {{ t("resetFilters") }}
        </button>
      </fieldset>
      <RouterLink :to="{name: 'order-new'}" class="btn btn-primary order-add col-start-2 row-start-2 justify-self-end lg:row-start-1"
                  :aria-label="t('addOrder')">
        <span class="hero-plus-micro" aria-hidden="true"></span>
        <span class="hidden lg:inline">{{ t("addOrder") }}</span>
      </RouterLink>
    </form>
    <ReadState :loading="loading" :failed="!!error" @retry="retry">
      <p v-if="!matchingOrders.length" id="spa-orders-empty" role="status"
         class="rounded-box border border-dashed border-base-300 p-8 text-center text-muted">
        {{ t("noOrders") }}
      </p>
      <div v-else class="overflow-hidden rounded-box border border-base-300 bg-base-100">
        <table id="spa-order-results" class="table archive-order-table block w-full sm:table">
          <thead class="sr-only sm:not-sr-only sm:text-muted">
            <tr>
              <th v-for="field in ['album', 'shop', 'releaseDate', 'status']" :key="field" scope="col"
                  class="first:pl-8 last:pr-8">
                {{ t(field) }}
              </th>
            </tr>
          </thead>
          <tbody class="block sm:table-row-group">
            <tr v-for="record in matchingOrders" :id="`spa-order-${record.id}`" :key="record.id"
                class="relative grid grid-cols-[minmax(0,1fr)_7rem] items-start gap-x-3 gap-y-1 px-2 py-3 hover:bg-base-200/50 focus-within:bg-base-200/50 sm:table-row sm:p-0">
              <td class="order-1 min-w-0 p-0 sm:p-3 sm:pl-7">
                <div class="flex items-start gap-3 sm:items-center">
                  <img v-if="record.cover && failedCovers.get(record.id) !== record.cover" :src="record.cover" alt=""
                       class="size-11 shrink-0 rounded-field object-cover" loading="lazy"
                       @error="failedCovers.set(record.id, record.cover)">
                  <span v-else class="archive-cover size-11 shrink-0 rounded-field" aria-hidden="true"></span>
                  <div class="min-w-0 wrap-anywhere">
                    <RouterLink :to="{name: 'order', params: {id: record.id}}"
                                class="font-bold focus-visible:underline after:absolute after:inset-0">
                      <span class="relative z-10 hover:underline">{{ record.album }}</span>
                    </RouterLink>
                     <p class="text-sm text-muted">
                       <span v-if="record.artist">{{ record.artist }} · </span>
                       {{ t(`format.${record.format}`) }}
                     </p>
                    <p v-if="record.releaseDate" class="text-xs text-muted sm:hidden">
                      {{ formatDate(record.releaseDate, display.language) }}
                    </p>
                  </div>
                </div>
              </td>
              <td class="hidden wrap-anywhere sm:table-cell">{{ record.shop }}</td>
              <td class="hidden text-sm sm:table-cell">{{ formatDate(record.releaseDate, display.language) }}</td>
              <td class="order-2 p-0 sm:p-3 sm:pr-7">
                <StatusBadge class="flex-col items-start sm:flex-row sm:items-center" :status="record.status"
                             :preorder="record.preorder" :preorder-id="`spa-order-${record.id}-preorder`" />
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </ReadState>
  </section>
</template>
