import {createApp} from "vue";
import {createRouter, createWebHistory} from "vue-router";
import App from "./App.vue";
import Dashboard from "./Dashboard.vue";
import NotFound from "./NotFound.vue";
import OrderDelete from "./OrderDelete.vue";
import OrderDetail from "./OrderDetail.vue";
import OrderEditor from "./OrderEditor.vue";
import OrderList from "./OrderList.vue";
import Settings from "./Settings.vue";
import {restoreListScroll} from "./listScroll.js";
import {rememberOrderListLocation, restoreOrderListLocation} from "./orderListLocation.js";
import "../css/app.css";

// Keep this pattern in sync with Caddyfile.
const orderPath = "/orders/:id([0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12})";

const router = createRouter({
    history: createWebHistory(import.meta.env.BASE_URL),
    scrollBehavior(to, from, savedPosition) {
        if (savedPosition && to.name === "orders") {
            return restoreListScroll(router.currentRoute, to, savedPosition);
        }
        return savedPosition ?? (to.path === from.path ? false : {top: 0});
    },
    routes: [
        {path: "/", name: "dashboard", component: Dashboard, meta: {title: "dashboard"}},
        {path: "/orders", name: "orders", component: OrderList, meta: {title: "orders"}},
        {path: orderPath, name: "order", component: OrderDetail, meta: {title: "orders"}},
        {path: "/orders/new", name: "order-new", component: OrderEditor, meta: {title: "newOrder"}},
        {path: `${orderPath}/edit`, name: "order-edit", component: OrderEditor, props: true, meta: {title: "edit"}},
        {path: `${orderPath}/delete`, name: "order-delete", component: OrderDelete, props: true, meta: {title: "delete"}},
        {path: "/settings", name: "settings", component: Settings, meta: {title: "settings"}},
        {path: "/:pathMatch(.*)*", name: "not-found", component: NotFound, meta: {title: "pageNotFound"}}
    ].flatMap(route => route.path.startsWith("/orders") ? [
        route,
        {
            path: route.path.replace("/orders", "/preorders"),
            redirect: to => ({name: route.name, params: to.params, query: to.query, hash: to.hash})
        }
    ] : [route])
});

router.beforeEach(restoreOrderListLocation);

router.beforeEach(to => {
    if (to.path.toLowerCase().startsWith("/orders") && to.name !== "not-found") {
        const status = [to.query.status].flat();
        if (status.some(value => value?.toLowerCase() === "preordered")) {
            return {name: to.name, params: to.params, query: {...to.query, status: status.map(value =>
                value?.toLowerCase() === "preordered" ? "ordered" : value)}, hash: to.hash, replace: true};
        }
    }
});

router.afterEach(rememberOrderListLocation);

createApp(App).use(router).mount("#app");
