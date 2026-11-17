<script setup>
import { computed } from 'vue';
const props = defineProps({ data: Object, busy: Boolean, label: { type: String, default: '列表分页' } });
defineEmits(['page']);
const pages = computed(() => Math.max(1, Math.ceil((props.data?.total || 0) / (props.data?.pageSize || 10))));
</script>
<template>
  <nav v-if="data" class="page-controls" :aria-label="label">
    <button type="button" :disabled="busy || data.page <= 1" @click="$emit('page', data.page - 1)">上一页</button>
    <span aria-live="polite">{{ data.page }} / {{ pages }} · 共 {{ data.total }} 条</span>
    <button type="button" :disabled="busy || data.page >= pages" @click="$emit('page', data.page + 1)">下一页</button>
  </nav>
</template>
