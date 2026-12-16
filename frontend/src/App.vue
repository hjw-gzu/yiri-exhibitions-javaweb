<script setup>
import { provide, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { auth, clearSession, roles } from './api';
import CuratorAssistant from './components/CuratorAssistant.vue';
const route = useRoute();
const router = useRouter();
const mobileOpen = ref(false);
const menuToggle = ref(null);
const assistantMount = ref(null);
provide('assistantMount', assistantMount);
const xiaoyi = ref(null);
function askXiaoyi(options = {}) {
  if (mobileOpen.value) menuToggle.value?.focus();
  closeMenu();
  xiaoyi.value?.open(options);
}
provide('askXiaoyi', askXiaoyi);
function closeMenu(returnFocus = false) {
  if (!mobileOpen.value) return;
  mobileOpen.value = false;
  if (returnFocus) menuToggle.value?.focus();
}
watch(() => route.fullPath, () => closeMenu());
function logout() {
  closeMenu();
  clearSession();
  router.push('/');
}
</script>
<template>
  <a class="skip-link" href="#main">跳到主要内容</a>
  <header class="header" @keydown.esc="closeMenu(true)">
    <RouterLink class="brand" to="/" aria-label="一日策展首页" @click="closeMenu()">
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
      ref="menuToggle"
      class="mobile-menu"
      :aria-expanded="mobileOpen"
      aria-controls="header-utilities"
      @click="mobileOpen = !mobileOpen"
    >
      {{ mobileOpen ? '关闭' : '菜单' }}
      <span aria-hidden="true">{{ mobileOpen ? '×' : '☰' }}</span>
    </button>
    <div id="header-utilities" class="header-utilities" :class="{ open: mobileOpen }">
      <nav id="main-nav" aria-label="主导航">
        <RouterLink
          to="/" @click="closeMenu()"
          :class="{ active: route.path === '/' || route.path.startsWith('/exhibitions/') }"
        >
          发现展览
        </RouterLink>
        <RouterLink to="/guide" @click="closeMenu()" :class="{ active: route.path === '/guide' }">策展指南</RouterLink>
        <RouterLink
          to="/workspace" @click="closeMenu()"
          :class="{ active: route.path === '/workspace' || route.path.startsWith('/loans/') || route.path.startsWith('/studio') }"
        >
          策展工作台
          <span aria-hidden="true">↗</span>
        </RouterLink>
        <button class="ask-nav" type="button" aria-haspopup="dialog" @click="askXiaoyi()">
          <svg viewBox="0 0 24 24" width="19" height="19" aria-hidden="true"><path d="M5 3h14a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2h-7l-6 4v-4H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z" fill="none" stroke="currentColor" stroke-width="2"/><path d="M8 9v3m4-3v3m4-3v3" stroke="currentColor" stroke-width="2"/></svg>
          问小一
        </button>
      </nav>
      <div class="header-account" v-if="auth.user">
        <RouterLink class="account-link" to="/workspace" @click="closeMenu()">
          <span class="avatar">{{ auth.user.displayName?.slice(0, 1) }}</span>
          <span>
            {{ auth.user.displayName }}
            <small>{{ roles[auth.user.role] }}</small>
          </span>
        </RouterLink>
        <button class="quiet-button" @click="logout">退出</button>
      </div>
      <div v-else class="header-account">
        <RouterLink class="login-link" to="/login" @click="closeMenu()">登录</RouterLink>
        <RouterLink class="btn small" to="/register" @click="closeMenu()">
          加入一日
          <span aria-hidden="true">↗</span>
        </RouterLink>
      </div>
    </div>
  </header>
  <main id="main"><RouterView /><CuratorAssistant ref="xiaoyi" /></main>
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
