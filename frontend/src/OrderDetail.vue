<script setup>
import {computed, inject} from "vue";
import {useRoute} from "vue-router";
import {formatDate, formatPrice, webUrl} from "./format.js";
import ReadState from "./ReadState.vue";
import StatusBadge from "./StatusBadge.vue";
import {useRead} from "./useRead.js";
import {useWrite} from "./useWrite.js";
import WriteErrors from "./WriteErrors.vue";

const route = useRoute();
const {display, notice, t} = inject("client");
const {pending, errors, write} = useWrite();
const detailFields = "id artist album status preorder quickTargets shop orderedAt releaseDate price coverUrl articleUrl orderUrl notes";
const {data, loading, error, retry} = useRead(`
    query OrderDetail($id: ID!) { order(id: $id) { ${detailFields} } }
`, () => ({id: route.params.id}));
const record = computed(() => data.value?.order);
const cover = computed(() => webUrl(record.value?.coverUrl));
const links = computed(() => ["articleUrl", "orderUrl"].map(field => {
    const label = record.value?.[field];
    return {field, label, href: webUrl(label)};
}));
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
  <section id="spa-order-detail" class="space-y-4">
    <RouterLink :to="{name: 'orders'}" class="link link-hover text-sm">
      <span class="hero-arrow-left-micro" aria-hidden="true"></span>{{ t("overview") }}
    </RouterLink>
    <ReadState :loading="loading" :failed="!!error" @retry="retry">
      <h1 v-if="!record" id="spa-order-not-found" class="text-2xl font-bold">{{ t("error.NOT_FOUND") }}</h1>
      <div v-else class="grid gap-6 sm:grid-cols-[12rem_minmax(0,1fr)]">
        <div class="w-40 sm:w-full">
          <img v-if="cover" id="spa-order-cover" :src="cover" :alt="t('coverOf').replace('{0}', () => record.album)"
               class="aspect-square w-full rounded-box border border-base-300 object-cover">
          <div v-else id="spa-order-cover-placeholder" aria-hidden="true"
               class="aspect-square w-full rounded-box border border-base-300 bg-base-200 p-4">
            <div class="vinyl size-full rounded-full opacity-80"></div>
          </div>
        </div>
        <div class="min-w-0 space-y-4">
          <div>
            <p v-if="record.artist" class="wrap-anywhere text-base-content/70">{{ record.artist }}</p>
            <h1 class="wrap-anywhere text-3xl font-bold">{{ record.album }}</h1>
            <div id="spa-order-status" class="mt-2">
              <StatusBadge :status="record.status" :preorder="record.preorder" preorder-id="spa-order-preorder" />
            </div>
          </div>
          <dl class="grid grid-cols-[auto_minmax(0,1fr)] gap-x-4 gap-y-2 text-sm">
            <dt class="text-base-content/70">{{ t("shop") }}</dt>
            <dd class="wrap-anywhere">{{ record.shop ?? "–" }}</dd>
            <dt class="text-base-content/70">{{ t("orderedAt") }}</dt>
            <dd>{{ formatDate(record.orderedAt, display.language) }}</dd>
            <dt class="text-base-content/70">{{ t("release") }}</dt>
            <dd>{{ formatDate(record.releaseDate, display.language) }}</dd>
            <template v-for="link in links" :key="link.field">
              <dt class="text-base-content/70">{{ t(link.field) }}</dt>
              <dd class="wrap-anywhere">
                <a v-if="link.href" :href="link.href" class="link link-primary"
                   target="_blank" rel="noopener noreferrer">{{ link.label }}</a>
                <span v-else>{{ link.label ?? "–" }}</span>
              </dd>
            </template>
            <dt class="text-base-content/70">{{ t("price") }}</dt>
            <dd id="spa-order-price">{{ formatPrice(record.price, display.language, display.currency) }}</dd>
          </dl>
          <div v-if="record.notes != null">
            <h2 class="text-sm text-base-content/70">{{ t("notes") }}</h2>
            <p class="wrap-anywhere whitespace-pre-line">{{ record.notes }}</p>
          </div>
          <WriteErrors id="spa-status-errors" :errors="errors" />
          <button v-if="needsRefresh" type="button" class="btn btn-sm" @click="refresh">{{ t("refresh") }}</button>
          <div v-if="record.quickTargets.length" id="spa-status-actions" class="flex flex-col gap-2 sm:flex-row sm:flex-wrap">
            <button v-for="target in record.quickTargets" :key="target" type="button"
                    class="btn btn-outline btn-sm" :disabled="pending || needsRefresh" @click="updateStatus(target)">
              {{ t(`mark.${target}`) }}
            </button>
          </div>
          <div class="flex flex-col gap-2 sm:flex-row sm:flex-wrap">
            <RouterLink :to="{name: 'order-edit', params: {id: record.id}}" class="btn btn-outline btn-sm">
              <span class="hero-pencil-square-micro" aria-hidden="true"></span>{{ t("edit") }}
            </RouterLink>
            <RouterLink :to="{name: 'order-delete', params: {id: record.id}}" class="btn btn-outline btn-error btn-sm">
              <span class="hero-trash-micro" aria-hidden="true"></span>{{ t("delete") }}
            </RouterLink>
          </div>
        </div>
      </div>
    </ReadState>
  </section>
</template>
