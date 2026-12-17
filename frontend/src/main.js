import { createApp } from 'vue';
import { createRouter, createWebHistory } from 'vue-router';
import App from './App.vue';
import Home from './views/Home.vue';
import Guide from './views/Guide.vue';
import Exhibition from './views/Exhibition.vue';
import Auth from './views/Auth.vue';
import Workspace from './views/Workspace.vue';
import Studio from './views/Studio.vue';
import Plan from './views/Plan.vue';
import './week3.css';
import './studio.css';
import Loan from './views/Loan.vue';
import NotFound from './views/NotFound.vue';
import { auth, restoreSession } from './api';
import './style.css';
import './refinement.css';
import './editorial-motion.css';
import './promenade-motion.css';
import './browse-and-desk.css';
import './editorial-details.css';
import './poster.css';
import './gallery.css';
import './desks.css';
import './agent.css';
import './curation.css';
import { reveal } from './reveal';
import { installMotion } from './motion';

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: Home, meta: { title: '发现展览' } },
    { path: '/guide', component: Guide, meta: { title: '完成一次策展' } },
    { path: '/exhibitions/:id(\\d+)', component: Exhibition, meta: { title: '展览详情' } },
    { path: '/login', component: Auth, meta: { title: '登录', guestOnly: true } },
    { path: '/register', component: Auth, meta: { title: '注册', guestOnly: true } },
    { path: '/workspace', component: Workspace, meta: { title: '我的工作台', requiresAuth: true } },
    {
      path: '/studio/exhibitions/:id(\\d+)/plan',
      component: Plan,
      meta: { title: '二维布展', requiresAuth: true },
    },
    { path: '/studio', component: Studio, meta: { title: '展览协作', requiresAuth: true } },
    { path: '/loans/:id(\\d+)', component: Loan, meta: { title: '借展记录', requiresAuth: true } },
    { path: '/:pathMatch(.*)*', component: NotFound, meta: { title: '页面未找到' } },
  ],
  scrollBehavior(to, from, saved) {
    return saved || (to.hash ? { el: to.hash, top: 100, behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth' } : { top: 0 });
  },
});
router.beforeEach(async (to) => {
  if (auth.token) await restoreSession();
  if (to.meta.requiresAuth && !auth.token)
    return { path: '/login', query: { redirect: to.fullPath } };
  if (to.meta.guestOnly && auth.user) return '/workspace';
});
router.afterEach((to) => {
  document.title = `${to.meta.title} · 一日策展`;
});
window.addEventListener('yiri:session-expired', () => {
  if (router.currentRoute.value.meta.requiresAuth)
    router.replace({ path: '/login', query: { expired: '1' } });
});
createApp(App).directive('reveal', reveal).use(router).mount('#app');
const disposeMotion = installMotion();
if (import.meta.hot) import.meta.hot.dispose(disposeMotion);
