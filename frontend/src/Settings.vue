<script setup>
import {computed, inject, ref, watch} from "vue";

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
  <section id="spa-settings" class="max-w-md space-y-4">
    <h1 class="text-2xl font-bold">{{ t("settings") }}</h1>
    <form id="spa-settings-form" @submit.prevent="save">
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
  </section>
</template>
