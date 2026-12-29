import {ref, watch} from "vue";

const storageKey = "presswerk.theme";
export const themes = ["system", "light", "dark"];

function normalize(value) {
    return themes.includes(value) ? value : "system";
}

function storedTheme() {
    try {
        return normalize(window.localStorage.getItem(storageKey));
    } catch {
        return "system";
    }
}

export const theme = ref(storedTheme());

watch(theme, value => {
    if (value === "system") {
        delete document.documentElement.dataset.theme;
    } else {
        document.documentElement.dataset.theme = value;
    }
}, {immediate: true, flush: "sync"});

export function selectTheme(value) {
    theme.value = normalize(value);
    try {
        window.localStorage.setItem(storageKey, theme.value);
    } catch {
        // Keep the selection active for this page when storage is unavailable.
    }
}

window.addEventListener("storage", event => {
    if (event.key === storageKey || event.key === null) {
        theme.value = storedTheme();
    }
});
