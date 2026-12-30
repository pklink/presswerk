<script setup>
import {computed, inject} from "vue";
import {useRoute} from "vue-router";
import {formatDate, formatPrice, webUrl} from "./format.js";
import {orderListLocation} from "./orderListLocation.js";
import ReadState from "./ReadState.vue";
import StatusBadge from "./StatusBadge.vue";
import {useRead} from "./useRead.js";
import {useWrite} from "./useWrite.js";
import WriteErrors from "./WriteErrors.vue";

const route = useRoute();
const {display, notice, t} = inject("client");
const {pending, errors, write} = useWrite();
const detailFields = "id artist album format status preorder quickTargets shop orderedAt releaseDate price coverUrl articleUrl orderUrl notes";
const {data, loading, error, retry} = useRead(`
    query OrderDetail($id: ID!) { order(id: $id) { ${detailFields} } }
`, () => ({id: route.params.id}));
const record = computed(() => data.value?.order);
const cover = computed(() => webUrl(record.value?.coverUrl));
const links = computed(() => ["articleUrl", "orderUrl"].map(field => {
    const value = record.value?.[field]?.trim();
    return {field, value, href: webUrl(value)};
}).filter(link => link.value));
const needsRefresh = computed(() => errors.value.some(({code}) =>
    code === "CONFLICT" || code === "INVALID_TRANSITION" || code === "NOT_FOUND"));

function refresh() {
    notice.value = null;
    errors.value = [];
    retry();
}

async function updateStatus(targetStatus) {
    if (!record.value || needsRefresh.value) {
        return;
    }
    notice.value = null;
    const order = await write("quickUpdateStatus", `
        mutation QuickUpdate($id: ID!, $expectedStatus: Status!, $targetStatus: Status!) {
            quickUpdateStatus(id: $id, expectedStatus: $expectedStatus, targetStatus: $targetStatus) {
                order { ${detailFields} } errors { field code }
            }
        }
    `, {id: record.value.id, expectedStatus: record.value.status, targetStatus});
    if (order) {
        data.value = {order};
        notice.value = "statusUpdated";
    }
}
</script>

<template>
  <section id="spa-order-detail" class="grid gap-4">
    <RouterLink :to="orderListLocation" class="link link-hover inline-flex w-fit items-center gap-2 py-2 text-sm">
      <span class="hero-arrow-left-micro" aria-hidden="true"></span>
      {{ t("overview") }}
    </RouterLink>
    <ReadState :loading="loading" :failed="!!error" @retry="retry">
      <h1 v-if="!record" id="spa-order-not-found">{{ t("error.NOT_FOUND") }}</h1>
      <div v-else class="grid grid-cols-[5.5rem_minmax(0,1fr)] items-start gap-x-4 gap-y-4 sm:grid-cols-[12rem_minmax(0,1fr)] sm:gap-x-6">
        <div class="sm:row-span-2">
          <img v-if="cover" id="spa-order-cover" :src="cover" :alt="t('coverOf').replace('{0}', () => record.album)"
               class="aspect-square w-full rounded-box border border-base-300 object-cover">
          <div v-else id="spa-order-cover-placeholder"
               class="archive-cover flex aspect-square w-full items-end justify-end rounded-box border border-base-300 p-1 sm:p-2">
            <span class="rounded-field bg-base-100 px-2 py-1 text-xs text-muted">{{ t("noCover") }}</span>
          </div>
        </div>
        <div class="flex min-w-0 max-w-xl flex-wrap items-start justify-between gap-x-4 gap-y-2">
          <div class="min-w-0 flex-[1_1_12rem]">
            <p v-if="record.artist" class="wrap-anywhere text-muted">{{ record.artist }}</p>
            <h1 class="wrap-anywhere max-sm:text-2xl">{{ record.album }}</h1>
            <div id="spa-order-status" class="mt-2">
              <StatusBadge :status="record.status" :preorder="record.preorder" preorder-id="spa-order-preorder" />
            </div>
          </div>
          <div class="flex items-center gap-1">
            <RouterLink :to="{name: 'order-edit', params: {id: record.id}}" class="btn btn-ghost btn-sm">
              <span class="hero-pencil-square-micro" aria-hidden="true"></span>{{ t("edit") }}
            </RouterLink>
            <button type="button" class="btn btn-ghost btn-square btn-sm" popovertarget="spa-order-actions"
                    :aria-label="t('moreOrderActions')">
              <span class="hero-ellipsis-horizontal-mini" aria-hidden="true"></span>
            </button>
            <div id="spa-order-actions" popover
                 class="rounded-box border border-base-300 bg-base-100 p-1 shadow-lg
                        [position-area:block-end_span-inline-start] supports-[position-area:block-end]:m-0">
              <RouterLink :to="{name: 'order-delete', params: {id: record.id}}" class="btn btn-ghost btn-sm text-error">
                <span class="hero-trash-micro" aria-hidden="true"></span>{{ t("delete") }}
              </RouterLink>
            </div>
          </div>
        </div>
        <div class="col-span-2 min-w-0 space-y-4 sm:col-span-1">
          <section aria-labelledby="spa-order-data-title" class="grid max-w-xl gap-4 rounded-box border border-base-300 bg-base-100 p-4 sm:p-5">
            <h2 id="spa-order-data-title" class="text-xl">{{ t("orderData") }}</h2>
            <dl class="grid grid-cols-[auto_minmax(0,1fr)] gap-x-4 gap-y-2 text-sm">
              <dt class="text-muted">{{ t("format") }}</dt>
              <dd id="spa-order-format">{{ t(`format.${record.format}`) }}</dd>
              <dt class="text-muted">{{ t("shop") }}</dt>
              <dd class="wrap-anywhere">{{ record.shop ?? "–" }}</dd>
              <dt class="text-muted">{{ t("orderedAt") }}</dt>
              <dd>{{ formatDate(record.orderedAt, display.language) }}</dd>
              <template v-if="record.releaseDate">
                <dt class="text-muted">{{ t("releaseDate") }}</dt>
                <dd>{{ formatDate(record.releaseDate, display.language) }}</dd>
              </template>
              <dt class="text-muted">{{ t("price") }}</dt>
              <dd id="spa-order-price">{{ formatPrice(record.price, display.language, display.currency) }}</dd>
            </dl>
            <ul v-if="links.length" class="flex flex-wrap gap-2 border-t border-base-300 pt-3">
              <li v-for="link in links" :key="link.field" class="min-w-0 wrap-anywhere">
                <a v-if="link.href" :href="link.href" class="btn btn-ghost btn-sm"
                   target="_blank" rel="noopener noreferrer">
                  <span class="hero-arrow-top-right-on-square-micro" aria-hidden="true"></span>
                  {{ t(`open.${link.field}`) }}
                </a>
                <span v-else class="text-sm">{{ t(link.field) }} · {{ link.value }}</span>
              </li>
            </ul>
            <p id="spa-order-id" class="wrap-anywhere text-xs text-muted">{{ t("orderId") }}: {{ record.id }}</p>
          </section>
          <div v-if="record.notes?.trim()">
            <h2 class="font-sans text-sm font-bold">{{ t("notes") }}</h2>
            <p class="wrap-anywhere whitespace-pre-line">{{ record.notes }}</p>
          </div>
          <WriteErrors id="spa-status-errors" :errors="errors" />
          <button v-if="needsRefresh" type="button" class="btn btn-sm" @click="refresh">{{ t("refresh") }}</button>
          <div v-if="record.quickTargets.length" id="spa-status-actions" class="flex flex-wrap gap-2">
            <button v-for="(target, index) in record.quickTargets" :key="target" type="button"
                    class="btn btn-sm"
                    :class="index === 0 ? 'btn-primary' : 'btn-ghost font-normal underline-offset-4 enabled:hover:underline'"
                    :disabled="pending || needsRefresh" @click="updateStatus(target)">
              {{ t(`mark.${target}`) }}
            </button>
          </div>
        </div>
      </div>
    </ReadState>
  </section>
</template>
