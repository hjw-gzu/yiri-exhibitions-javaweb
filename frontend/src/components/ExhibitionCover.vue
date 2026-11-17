<script setup>
import { ref, watch } from 'vue';
import { mediaUrl } from '../api';
const props = defineProps({ path: String, title: String, thumbnail: Boolean, eager: Boolean });
const failed = ref(false);
watch(() => props.path, () => { failed.value = false; });
</script>
<template>
  <figure class="desk-cover" :class="{ 'desk-cover-thumb': thumbnail }">
    <img v-if="path && !failed" :src="mediaUrl(path)" :alt="thumbnail ? '' : title + '的展览封面'"
      :loading="eager ? 'eager' : 'lazy'" @error="failed = true" />
    <template v-else>
      <img src="/art/city-scenes/dawn.jpg" alt="" :loading="eager ? 'eager' : 'lazy'" />
      <figcaption v-if="!thumbnail">城市插画 · 暂无公开封面</figcaption>
    </template>
  </figure>
</template>
