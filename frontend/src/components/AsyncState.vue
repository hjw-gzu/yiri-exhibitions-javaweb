<script setup>
defineProps({
  loading: Boolean,
  error: String,
  empty: Boolean,
  emptyTitle: { type: String, default: '这里还没有内容' },
  emptyText: String,
});
defineEmits(['retry']);
</script>
<template>
  <div v-if="loading" class="async-state" role="status">
    <span class="loader"></span>
    <p>正在整理展览信息…</p>
  </div>
  <div v-else-if="error" class="async-state error-state" role="alert">
    <span class="state-mark">!</span>
    <h3>暂时没能加载</h3>
    <p>{{ error }}</p>
    <button class="btn small" @click="$emit('retry')">重新加载 ↻</button>
  </div>
  <div v-else-if="empty" class="async-state">
    <span class="state-mark">○</span>
    <h3>{{ emptyTitle }}</h3>
    <p>{{ emptyText || '可以换个条件再看看，或稍后回来。' }}</p>
  </div>
  <slot v-else />
</template>
