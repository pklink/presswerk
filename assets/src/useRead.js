import {inject, ref, shallowRef, watch} from "vue";
import {graphql} from "./graphql.js";

export function useRead(query, variables = () => undefined) {
    const {config, load} = inject("client");
    const data = shallowRef(null);
    const loading = ref(true);
    const error = shallowRef(null);
    const revision = ref(0);

    watch([config, variables, revision], async ([client, input], previous, onCleanup) => {
        const request = new AbortController();
        onCleanup(() => request.abort());
        loading.value = true;
        error.value = null;
        try {
            const result = await graphql(client, query, input, {signal: request.signal});
            if (!request.signal.aborted) {
                data.value = result;
            }
        } catch (failure) {
            if (!request.signal.aborted) {
                error.value = failure;
            }
        } finally {
            if (!request.signal.aborted) {
                loading.value = false;
            }
        }
    }, {immediate: true});

    function retry() {
        if (error.value?.kind === "http" && error.value.details === 403) {
            load();
        } else {
            revision.value++;
        }
    }

    return {data, loading, error, retry};
}
