import {ref, shallowRef, watch} from "vue";
import {graphql} from "./graphql.js";

export function useRead(query, variables = () => undefined) {
    const data = shallowRef(null);
    const loading = ref(true);
    const error = shallowRef(null);
    const revision = ref(0);

    watch([variables, revision], async ([input], previous, onCleanup) => {
        const request = new AbortController();
        onCleanup(() => request.abort());
        loading.value = true;
        error.value = null;
        try {
            const result = await graphql(query, input, {signal: request.signal});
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
        revision.value++;
    }

    return {data, loading, error, retry};
}
