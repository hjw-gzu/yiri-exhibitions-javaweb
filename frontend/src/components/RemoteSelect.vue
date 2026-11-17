<script setup>
import { ref, watch, computed, useId, onBeforeUnmount } from 'vue';
import { readPage } from '../studio';
import PageControls from './PageControls.vue';
const props = defineProps({ modelValue: [String, Number], path: String, label: String,
  searchable: { type: Boolean, default: true }, required: Boolean, initialLabel: String,
  itemLabel: { type: Function, default: row => row.name || row.title || row.displayName || row.code } });
const emit = defineEmits(['update:modelValue']);
const id = useId(), keyword = ref(''), data = ref(null), busy = ref(false), error = ref(''), selectedLabel = ref('');
let controller;
const missing = computed(() => props.modelValue && !data.value?.records.some(x => String(x.id) === String(props.modelValue)));
async function load(page = 1) {
  controller?.abort(); const current = new AbortController(); controller = current;
  busy.value = true; error.value = '';
  try { data.value = await readPage(props.path, page, 10, props.searchable ? { keyword: keyword.value.trim() } : {}, current.signal); }
  catch (e) { if (e.name !== 'AbortError') error.value = e.message; }
  finally { if (current === controller) busy.value = false; }
}
function select(event) {
  const row = data.value?.records.find(x => String(x.id) === event.target.value);
  selectedLabel.value = row ? props.itemLabel(row) : '';
  emit('update:modelValue', event.target.value);
}
watch(() => props.path, () => { keyword.value = ''; load(); }, { immediate: true });
onBeforeUnmount(() => controller?.abort());
</script>
<template>
  <div class="remote-select">
    <label :for="id">{{ label }}</label>
    <div v-if="searchable" class="desk-search-form">
      <input v-model="keyword" :aria-label="'查找' + label" placeholder="输入名称后查找" maxlength="160" @keydown.enter.prevent="load(1)" />
      <button type="button" :disabled="busy" @click="load(1)">查找</button>
    </div>
    <select :id="id" :value="modelValue" :required="required" :disabled="busy" @change="select">
      <option value="" disabled>请选择{{ label }}</option>
      <option v-if="missing" :value="modelValue">{{ selectedLabel || initialLabel || '已选记录 #' + modelValue }}</option>
      <option v-for="row in data?.records" :key="row.id" :value="row.id">{{ itemLabel(row) }}</option>
    </select>
    <p v-if="busy" class="remote-hint" role="status">正在查找…</p>
    <p v-else-if="error" role="alert">{{ error }} <button type="button" @click="load()">重试</button></p>
    <p v-else-if="data && !data.total" class="remote-hint">没有符合条件的记录。</p>
    <PageControls v-if="data?.total > 10" :data="data" :busy="busy" :label="label + '选项分页'" @page="load" />
  </div>
</template>
