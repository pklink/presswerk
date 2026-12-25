import {createApp} from "vue";
import {createRouter, createWebHistory} from "vue-router";
import App from "./App.vue";
import Dashboard from "./Dashboard.vue";
import PreorderDetail from "./PreorderDetail.vue";
import PreorderList from "./PreorderList.vue";
import "../css/app.css";

const router = createRouter({
    history: createWebHistory(import.meta.env.BASE_URL),
    scrollBehavior(to, from, savedPosition) {
        return savedPosition ?? (to.path === from.path ? false : {top: 0});
    },
    routes: [
        {path: "/", name: "dashboard", component: Dashboard, meta: {title: "dashboard"}},
        {path: "/preorders", name: "preorders", component: PreorderList, meta: {title: "preorders"}},
        {path: "/preorders/:id(-?[0-9]+)", name: "preorder", component: PreorderDetail, meta: {title: "preorders"}}
    ]
});

createApp(App).use(router).mount("#app");
