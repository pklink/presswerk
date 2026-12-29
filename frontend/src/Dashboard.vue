<script setup>
import {inject} from "vue";
import {formatDate, formatMonth} from "./format.js";
import ReadState from "./ReadState.vue";
import StatusBadge from "./StatusBadge.vue";
import {useRead} from "./useRead.js";

const {display, t} = inject("client");
const {data, loading, error, retry} = useRead(`
    query Dashboard {
        dashboard { open received cancelled months { month orders { id artist album releaseDate status preorder } } }
    }
`);
</script>

<template>
  <section id="spa-dashboard" class="space-y-6">
    <div>
      <h1 class="sr-only lg:not-sr-only">{{ t("dashboard") }}</h1>
      <p class="text-muted">{{ t("tagline") }}</p>
    </div>
    <ReadState :loading="loading" :failed="!!error" @retry="retry">
      <dl class="grid grid-cols-3 gap-2 sm:gap-4">
        <div v-for="stat in ['open', 'received', 'cancelled']" :key="stat"
             class="flex flex-col-reverse justify-end rounded-box border bg-base-100 p-4"
             :class="stat === 'open' ? 'border-primary' : 'border-base-300'">
          <dt class="text-sm text-muted">{{ t(stat) }}</dt>
          <dd :id="`spa-stat-${stat}`" class="archive-metric" :class="{'text-primary': stat === 'open'}">
            {{ data.dashboard[stat] }}
          </dd>
        </div>
      </dl>
      <section class="space-y-4">
        <h2>{{ t("openByMonth") }}</h2>
        <div v-if="!data.dashboard.months.length" id="spa-upcoming-empty"
             class="rounded-box border border-dashed border-base-300 p-8 text-center text-muted">
          <p>{{ t("noOpen") }}</p>
          <RouterLink :to="{name: 'order-new'}" class="btn btn-primary btn-sm mt-3">{{ t("addOrder") }}</RouterLink>
        </div>
        <div v-for="group in data.dashboard.months" :id="`spa-month-${group.month}`" :key="group.month">
          <h3 class="mb-2">
            {{ formatMonth(group.month, display.language) }}
          </h3>
          <ul class="divide-y divide-base-300 rounded-box border border-base-300 bg-base-100">
            <li v-for="record in group.orders" :key="record.id">
              <RouterLink :to="{name: 'order', params: {id: record.id}}"
                          class="flex flex-col gap-2 p-3 hover:bg-base-200 sm:flex-row sm:justify-between">
                <span class="min-w-0 wrap-anywhere">
                  <strong v-if="record.artist">{{ record.artist }} – </strong>{{ record.album }}
                </span>
                <span class="flex flex-wrap items-center gap-3 text-sm sm:shrink-0">
                  <time :datetime="record.releaseDate">{{ formatDate(record.releaseDate, display.language) }}</time>
                  <StatusBadge :status="record.status" :preorder="record.preorder"
                               :preorder-id="`spa-release-order-${record.id}-preorder`" />
                </span>
              </RouterLink>
            </li>
          </ul>
        </div>
      </section>
    </ReadState>
  </section>
</template>
