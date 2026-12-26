import {shallowRef, watch} from "vue";

export const renderedListRoute = shallowRef(null);

export function restoreListScroll(currentRoute, destination, position) {
    if (currentRoute.value !== destination) return false;
    if (renderedListRoute.value === destination) return position;

    return new Promise(resolve => {
        const stop = watch([currentRoute, renderedListRoute], ([current, rendered]) => {
            if (current !== destination || rendered === destination) {
                stop();
                resolve(current === destination ? position : false);
            }
        });
    });
}
