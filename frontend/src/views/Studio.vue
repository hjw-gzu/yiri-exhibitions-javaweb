<script setup>
import { computed, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { auth } from '../api';
import InventoryDesk from '../components/InventoryDesk.vue';
import ExhibitionDesk from '../components/ExhibitionDesk.vue';
const role = computed(() => auth.user?.role);
const route = useRoute();
const router=useRouter();
const current=ref(null);
const tab=computed(()=>route.query.show || route.query.tab==='shows' || !['ADMIN','PROVIDER'].includes(role.value) ? 'shows' : 'inventory');
const titles={CURATOR:'我的策展室',PROVIDER:'我的参展台',STAFF:'现场执行',ADMIN:'场地与展览'};
const intro=computed(()=>({
  CURATOR:'定主题、排展期，再向作品提供者发出邀请。',
  PROVIDER:'先登记作品与实物，再从开放征集的展览中选一场。',
  STAFF:'按场次核对接收、安装、撤展与归还。',
  ADMIN:'登记场地和固定展位，供策展人选择。'
})[role.value]);
function switchTab(name){
  if(tab.value!==name) router.push({path:'/studio',query:{tab:name}});
}
const inventoryTitle = computed(() => (role.value === 'ADMIN' ? '合作场地' : '作品与实物'));
</script>
<template>
  <main class="studio shell">
    <div class="studio-trail">
      <RouterLink to="/workspace">← 我的工作台</RouterLink>
      <span>{{auth.user?.displayName}} · {{ { ADMIN:'管理员', CURATOR:'策展人', STAFF:'现场工作人员', PROVIDER:'作品提供者'}[role] }}</span>
    </div>
    <header class="curation-entry">
      <div><h1>{{titles[role]}}</h1><p>{{intro}}</p></div>
      <button v-if="role==='CURATOR'" class="print-btn" :disabled="!current?.canCreate" @click="current.begin(false)"><span aria-hidden="true">＋</span> 新建展览</button>
      <button v-else-if="tab==='inventory'" class="print-btn" :disabled="!current?.canCreate" @click="current.begin('parent')"><span aria-hidden="true">＋</span> {{role==='ADMIN'?'新增场地':'新增作品'}}</button>
      <div class="studio-prints" aria-hidden="true">
        <img src="/art/editorial/landscape.webp" alt="" />
        <img src="/art/editorial/plum-and-bamboo.webp" alt="" />
      </div>
    </header>
    <nav class="desk-tabs" aria-label="协作分区">
      <button
        v-if="['ADMIN', 'PROVIDER'].includes(role)"
        :aria-pressed="tab === 'inventory'"
        @click="switchTab('inventory')"
      >
        {{ inventoryTitle }}
      </button>
      <button :aria-pressed="tab === 'shows'" @click="switchTab('shows')">
        {{ role === 'PROVIDER' ? '征集与参展' : '展览执行' }}
      </button>
      <RouterLink to="/workspace?tab=loans">借展档案 ↗</RouterLink>
      <RouterLink to="/guide">策展指南</RouterLink>
    </nav>
    <InventoryDesk ref="current" v-if="tab === 'inventory'" />
    <ExhibitionDesk ref="current" v-else />
  </main>
</template>
