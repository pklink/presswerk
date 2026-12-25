import {inject, onScopeDispose, ref, shallowRef} from "vue";
import {graphql} from "./graphql.js";

export function useWrite() {
    const {config} = inject("client");
    const pending = ref(false);
    const errors = shallowRef([]);
    let active = true;
    onScopeDispose(() => { active = false; });

    async function write(mutationField, query, variables) {
        if (pending.value) {
            return null;
        }
        pending.value = true;
        errors.value = [];
        try {
            const result = await graphql(config.value, query, variables, {mutationField});
            const preorder = result[mutationField]?.preorder;
            if (!preorder) {
                throw new Error("The mutation did not return a preorder");
            }
            return active ? preorder : null;
        } catch (error) {
            if (active) {
                errors.value = error.kind === "mutation" ? error.details : [{code: "REQUEST_FAILED"}];
            }
            return null;
        } finally {
            pending.value = false;
        }
    }

    return {pending, errors, write};
}
