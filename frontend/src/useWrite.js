import {onScopeDispose, ref, shallowRef} from "vue";
import {graphql} from "./graphql.js";

export function useWrite(resultField = "preorder") {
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
            const result = await graphql(query, variables, {mutationField});
            const value = result[mutationField]?.[resultField];
            if (!value) {
                throw new Error(`The mutation did not return ${resultField}`);
            }
            return active ? value : null;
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
