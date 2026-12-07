<script setup>
import { computed, ref } from 'vue';
import { useRoute } from 'vue-router';
import { auth } from '../api';
import InventoryDesk from '../components/InventoryDesk.vue';
import ExhibitionDesk from '../components/ExhibitionDesk.vue';
const role = computed(() => auth.user?.role);
const route = useRoute();
const tab = ref(
  route.query.show || route.query.tab === 'shows'
    ? 'shows'
    : role.value === 'ADMIN' || role.value === 'PROVIDER'
      ? 'inventory'
      : 'shows'
);
const inventoryTitle = computed(() => (role.value === 'ADMIN' ? '合作场地' : '作品与实物'));
</script>
<template>
  <main class="studio shell">
    <RouterLink class="back-link" to="/workspace">← 我的工作台</RouterLink>
    <header class="studio-title">
      <div>
        <h1>展览协作</h1>
        <p>
          {{ auth.user?.displayName }} ·
          {{
            { ADMIN: '管理视图', CURATOR: '策展人', STAFF: '现场工作人员', PROVIDER: '作品提供者' }[
              role
            ]
          }}
        </p>
      </div>
      <div class="studio-scenes" aria-hidden="true">
        <img src="/art/editorial/landscape.webp" alt="" width="720" height="655" />
        <img src="/art/editorial/plum-and-bamboo.webp" alt="" width="440" height="674" />
      </div>
    </header>
    <nav class="desk-tabs" aria-label="协作分区">
      <button
        v-if="['ADMIN', 'PROVIDER'].includes(role)"
        :aria-pressed="tab === 'inventory'"
        @click="tab = 'inventory'"
      >
        {{ inventoryTitle }}
      </button>
      <button :aria-pressed="tab === 'shows'" @click="tab = 'shows'">
        {{ role === 'PROVIDER' ? '征集与参展' : '展览执行' }}
      </button>
      <RouterLink to="/workspace?tab=loans">借展档案 ↗</RouterLink>
      <RouterLink to="/guide">策展指南</RouterLink>
    </nav>
    <InventoryDesk v-if="tab === 'inventory'" />
    <ExhibitionDesk v-else />
  </main>
</template>
