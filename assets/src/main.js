import {createApp} from "vue";
import {createRouter, createWebHistory, RouterView} from "vue-router";
import PreorderPreview from "./PreorderPreview.vue";
import "../css/app.css";

const router = createRouter({
    history: createWebHistory(import.meta.env.BASE_URL),
    routes: [
        {path: "/", redirect: "/preorders"},
        {path: "/preorders", component: PreorderPreview}
    ]
});

createApp(RouterView).use(router).mount("#app");
