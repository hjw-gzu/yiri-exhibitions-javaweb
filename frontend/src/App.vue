<script setup>
import { provide, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { auth, clearSession, roles } from './api';
import CuratorAssistant from './components/CuratorAssistant.vue';
const route = useRoute();
const router = useRouter();
const mobileOpen = ref(false);
const assistantMount = ref(null);
provide('assistantMount', assistantMount);
watch(
  () => route.path,
  () => {
    mobileOpen.value = false;
  }
);
function logout() {
  clearSession();
  router.push('/');
}
</script>
<template>
  <a class="skip-link" href="#main">跳到主要内容</a>
  <header class="header">
    <RouterLink class="brand" to="/" aria-label="一日策展首页">
      <span class="brand-seal" aria-hidden="true">
        一
        <br />
        日
      </span>
      <span class="brand-name">
        一日策展
        <small>YIRI EXHIBITIONS</small>
      </span>
    </RouterLink>
    <button
      class="mobile-menu"
      :aria-expanded="mobileOpen"
      aria-controls="main-nav"
      @click="mobileOpen = !mobileOpen"
    >
      {{ mobileOpen ? '关闭' : '菜单' }}
      <span aria-hidden="true">{{ mobileOpen ? '×' : '☰' }}</span>
    </button>
    <nav id="main-nav" :class="{ open: mobileOpen }" aria-label="主导航">
      <RouterLink
        to="/"
        :class="{ active: route.path === '/' || route.path.startsWith('/exhibitions/') }"
      >
        发现展览
      </RouterLink>
      <RouterLink to="/guide" :class="{ active: route.path === '/guide' }">策展指南</RouterLink>
      <RouterLink
        to="/workspace"
        :class="{ active: route.path === '/workspace' || route.path.startsWith('/loans/') }"
      >
        策展工作台
        <span aria-hidden="true">↗</span>
      </RouterLink>
    </nav>
    <div class="header-account" v-if="auth.user">
      <RouterLink class="account-link" to="/workspace">
        <span class="avatar">{{ auth.user.displayName?.slice(0, 1) }}</span>
        <span>
          {{ auth.user.displayName }}
          <small>{{ roles[auth.user.role] }}</small>
        </span>
      </RouterLink>
      <button class="quiet-button" @click="logout">退出</button>
    </div>
    <div v-else class="header-account">
      <RouterLink class="login-link" to="/login">登录</RouterLink>
      <RouterLink class="btn small" to="/register">
        加入一日
        <span aria-hidden="true">↗</span>
      </RouterLink>
    </div>
  </header>
  <main id="main"><CuratorAssistant /><RouterView /></main>
  <footer class="footer">
    <div class="footer-top">
      <RouterLink class="footer-brand" to="/">
        一日策展
        <span>把作品交给空间，把相遇留给日常。</span>
      </RouterLink>
      <div>
        <RouterLink to="/">发现展览</RouterLink>
        <RouterLink to="/workspace">我的工作台</RouterLink>
        <RouterLink to="/#about">了解一日</RouterLink>
      </div>
    </div>
    <div class="footer-bottom">
      <span>YIRI EXHIBITIONS © 2026</span>
      <span>课程案例 · 馆藏作品注明来源，展览安排与借展记录为演示</span>
      <span>城市微展览协同平台</span>
    </div>
  </footer>
</template>
