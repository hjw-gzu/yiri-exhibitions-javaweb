<script setup>
import { ref, onMounted } from 'vue';
import { roles, auth, clearSession } from '../api';
import { change, read, useOperation } from '../studio';
const pageSize = 10,
  keyword = ref(''),
  role = ref(''),
  enabled = ref(''),
  data = ref(null),
  editing = ref(null),
  reason = ref(''),
  editRole = ref(''),
  on = ref(true);
const { execute, busy, error, message } = useOperation();
async function load(page = 1) {
  const search = new URLSearchParams({ page, pageSize });
  if (keyword.value.trim()) search.set('keyword', keyword.value.trim());
  if (role.value) search.set('role', role.value);
  if (enabled.value !== '') search.set('enabled', enabled.value);
  data.value = await read('/users?' + search);
  editing.value = null;
}
function edit(item) {
  editing.value = item;
  editRole.value = item.role;
  on.value = item.enabled;
  reason.value = '';
}
async function save() {
  await execute(async () => {
    const item = editing.value;
    await change(
      '/users/' + item.id,
      {
        expectedVersion: item.version,
        role: editRole.value,
        enabled: on.value,
        reason: reason.value,
      },
      'PATCH'
    );
    if (String(item.id) === String(auth.user.id) && (editRole.value !== 'ADMIN' || !on.value)) {
      clearSession();
      window.dispatchEvent(new Event('yiri:session-expired'));
      return;
    }
    await load(data.value.page);
    message.value = '账号权限已更新';
  });
}
onMounted(() => execute(load));
</script>
<template>
  <section class="desk-paper">
    <form class="desk-form" @submit.prevent="execute(() => load(1))">
      <label>
        查询账号
        <input v-model="keyword" placeholder="账号或姓名" />
      </label>
      <label>
        角色
        <select v-model="role">
          <option value="">全部角色</option>
          <option v-for="(label, k) in roles" :key="k" :value="k">{{ label }}</option>
        </select>
      </label>
      <label>
        状态
        <select v-model="enabled">
          <option value="">全部状态</option>
          <option value="true">启用</option>
          <option value="false">停用</option>
        </select>
      </label>
      <button class="btn small" :disabled="busy">查询账号</button>
    </form>
    <div v-for="u in data?.records" :key="u.id" class="desk-line">
      <div>
        <strong>{{ u.displayName }}</strong>
        <small>
          {{ u.username }} · {{ roles[u.role] }} · {{ u.enabled ? '已启用' : '已停用' }}
        </small>
      </div>
      <button @click="edit(u)" :disabled="busy">调整 {{ u.displayName }}</button>
    </div>
    <p v-if="data && !data.records.length">没有匹配的账号。</p>
    <div class="desk-buttons" v-if="data">
      <button :disabled="busy || data.page === 1" @click="execute(() => load(data.page - 1))">
        上一页
      </button>
      <span>第 {{ data.page }} 页 · 共 {{ data.total }} 人</span>
      <button
        :disabled="busy || data.page * pageSize >= data.total"
        @click="execute(() => load(data.page + 1))"
      >
        下一页
      </button>
    </div>
    <form v-if="editing" class="desk-form" @submit.prevent="save">
      <h3>{{ editing.displayName }} · 权限调整</h3>
      <label>
        新角色
        <select v-model="editRole">
          <option v-for="(label, k) in roles" :key="k" :value="k">{{ label }}</option>
        </select>
      </label>
      <label>
        <input type="checkbox" v-model="on" />
        启用账号
      </label>
      <label>
        调整原因
        <input required maxlength="500" v-model="reason" />
      </label>
      <div class="desk-buttons">
        <button
          class="btn small"
          :disabled="busy || (editRole === editing.role && on === editing.enabled)"
        >
          保存权限
        </button>
        <button type="button" @click="editing = null">取消</button>
      </div>
    </form>
    <p v-if="error" role="alert">
      {{ error }}
      <button @click="execute(() => load(data?.page || 1))">重新读取</button>
    </p>
    <p role="status">{{ message }}</p>
  </section>
</template>
