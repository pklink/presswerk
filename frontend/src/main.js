import {createApp} from "vue";
import {createRouter, createWebHistory} from "vue-router";
import App from "./App.vue";
import Dashboard from "./Dashboard.vue";
import NotFound from "./NotFound.vue";
import PreorderDelete from "./PreorderDelete.vue";
import PreorderDetail from "./PreorderDetail.vue";
import PreorderEditor from "./PreorderEditor.vue";
import PreorderList from "./PreorderList.vue";
import Settings from "./Settings.vue";
import {restoreListScroll} from "./listScroll.js";
import "../css/app.css";

const router = createRouter({
    history: createWebHistory(import.meta.env.BASE_URL),
    scrollBehavior(to, from, savedPosition) {
        if (savedPosition && to.name === "preorders") {
            return restoreListScroll(router.currentRoute, to, savedPosition);
        }
        return savedPosition ?? (to.path === from.path ? false : {top: 0});
    },
    routes: [
        {path: "/", name: "dashboard", component: Dashboard, meta: {title: "dashboard"}},
        {path: "/preorders", name: "preorders", component: PreorderList, meta: {title: "preorders"}},
        {path: "/preorders/:id(-?[0-9]+)", name: "preorder", component: PreorderDetail, meta: {title: "preorders"}},
        {path: "/preorders/new", name: "preorder-new", component: PreorderEditor, meta: {title: "newPreorder"}},
        {path: "/preorders/:id(-?[0-9]+)/edit", name: "preorder-edit", component: PreorderEditor, props: true, meta: {title: "edit"}},
        {path: "/preorders/:id(-?[0-9]+)/delete", name: "preorder-delete", component: PreorderDelete, props: true, meta: {title: "delete"}},
        {path: "/settings", name: "settings", component: Settings, meta: {title: "settings"}},
        {path: "/:pathMatch(.*)*", name: "not-found", component: NotFound, meta: {title: "pageNotFound"}}
    ]
});

createApp(App).use(router).mount("#app");
