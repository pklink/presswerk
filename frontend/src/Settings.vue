<script setup>
import {computed, inject, ref, watch} from "vue";

import {selectTheme, theme, themes} from "./theme.js";

const {display, availableCurrencies, notice, t, settingsPending, settingsErrors, saveSettings} = inject("client");
const language = ref(display.value.language);
const currency = ref(display.value.currency);
const currencyNames = computed(() => new Intl.DisplayNames(display.value.language, {type: "currency"}));
const currencyInput = ref(null);
const invalidCurrency = ref(false);
const saveFailed = ref(false);
const stale = computed(() => saveFailed.value && settingsErrors.value.some(({code}) => code === "STALE_EDIT"));

watch(display, settings => {
    language.value = settings.language;
    currency.value = settings.currency;
});

async function save() {
    if (settingsPending.value) {
        return;
    }
    notice.value = null;
    saveFailed.value = false;
    const input = currency.value.trim();
    const code = input.toUpperCase();
    invalidCurrency.value = !/^[A-Za-z]{3}$/.test(input) || !availableCurrencies.value.includes(code);
    if (invalidCurrency.value) {
        currencyInput.value.focus();
        return;
    }

    currency.value = code;
    const changes = {};
    if (language.value !== display.value.language) {
        changes.language = {value: language.value, expectedVersion: display.value.languageVersion};
    }
    if (code !== display.value.currency) {
        changes.currency = {value: code, expectedVersion: display.value.currencyVersion};
    }
    if (Object.keys(changes).length) {
        saveFailed.value = !await saveSettings(changes);
    }
}
</script>

<template>
  <section id="spa-settings" class="grid max-w-md items-start gap-4 lg:max-w-4xl lg:grid-cols-2 lg:gap-x-6">
    <h1 class="sr-only lg:not-sr-only lg:col-span-2 lg:pb-2">{{ t("settings") }}</h1>
    <form id="spa-settings-form" class="rounded-box border border-base-300 bg-base-100 p-4" @submit.prevent="save">
      <fieldset :disabled="settingsPending" class="space-y-4">
        <div class="grid gap-1">
          <label for="spa-settings-language" class="text-sm font-medium">{{ t("language") }}</label>
          <select id="spa-settings-language" v-model="language" class="select w-full">
            <option value="en" lang="en">English</option>
            <option value="de" lang="de">Deutsch</option>
          </select>
        </div>
        <div class="grid gap-1">
          <label for="spa-settings-currency" class="text-sm font-medium">{{ t("displayCurrency") }}</label>
          <input id="spa-settings-currency" ref="currencyInput" v-model="currency" class="input w-full"
                 list="spa-settings-currency-options" autocomplete="off" autocapitalize="characters" spellcheck="false"
                 :aria-invalid="invalidCurrency || undefined"
                 :aria-describedby="invalidCurrency ? 'spa-settings-currency-hint spa-settings-currency-error' : 'spa-settings-currency-hint'"
                 @input="invalidCurrency = false">
          <datalist id="spa-settings-currency-options">
            <option v-for="code in availableCurrencies" :key="code" :value="code" :label="currencyNames.of(code)"></option>
          </datalist>
          <p id="spa-settings-currency-hint" class="text-sm">{{ t("currencyHint") }}</p>
          <p v-if="invalidCurrency" id="spa-settings-currency-error" class="text-error text-sm" role="alert">
            {{ t("invalidCurrency") }}
          </p>
        </div>
        <div v-if="stale" class="alert alert-error" role="alert">
          <p>{{ t("settingsConflict") }}</p>
          <RouterLink to="/settings" target="_blank" rel="noopener" class="link">{{ t("openCurrentEdit") }}</RouterLink>
        </div>
        <p v-else-if="saveFailed" class="alert alert-error" role="alert">{{ t("error.REQUEST_FAILED") }}</p>
        <button type="submit" class="btn btn-primary">{{ t("save") }}</button>
      </fieldset>
    </form>
    <div class="grid gap-1 rounded-box border border-base-300 bg-base-100 p-4">
      <label for="spa-settings-theme" class="text-sm font-bold">{{ t("theme") }}</label>
      <select id="spa-settings-theme" class="select w-full" :value="theme" @change="selectTheme($event.target.value)"
              aria-describedby="spa-settings-theme-hint">
        <option v-for="option in themes" :key="option" :value="option">{{ t(`theme.${option}`) }}</option>
      </select>
      <p id="spa-settings-theme-hint" class="text-sm text-muted">{{ t("themeHint") }}</p>
    </div>
  </section>
</template>
