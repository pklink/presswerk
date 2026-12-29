import {shallowRef} from "vue";
import {parseQuery, START_LOCATION, stringifyQuery} from "vue-router";

const storageKey = "presswerk.orderListFilters";
const filterKeys = ["status", "kind", "sort"];

function filterQuery(query) {
    return Object.fromEntries(Object.entries(query).filter(([key]) => filterKeys.includes(key)));
}

function storedQuery() {
    try {
        return filterQuery(parseQuery(window.localStorage.getItem(storageKey) ?? ""));
    } catch {
        return {};
    }
}

export const orderListLocation = shallowRef({name: "orders", query: storedQuery()});

export function restoreOrderListLocation(to, from) {
    if (from !== START_LOCATION || to.name !== "orders") {
        return;
    }

    const savedLocation = orderListLocation.value;
    if (!Object.keys(to.query).length && Object.keys(savedLocation.query).length) {
        return {...savedLocation, hash: to.hash, replace: true};
    }
}

export function rememberOrderListLocation(to, _from, failure) {
    if (!failure && to.name === "orders") {
        orderListLocation.value = {name: "orders", query: to.query};
        try {
            window.localStorage.setItem(storageKey, stringifyQuery(filterQuery(to.query)));
        } catch {
            // Keep the filters active when storage is unavailable.
        }
    }
}
