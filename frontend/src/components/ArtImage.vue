<script setup>
import { computed, ref, watch } from 'vue';
import { mediaUrl } from '../api';
const props = defineProps({
  path: String,
  alt: String,
  variant: { type: String, default: 'city' },
  decorative: Boolean,
  eager: Boolean,
});
const failed = ref(false);
const source = computed(() => mediaUrl(props.path));
watch(
  () => props.path,
  () => {
    failed.value = false;
  }
);
</script>
<template>
  <div class="art-image">
    <img
      v-if="source && !failed"
      :src="source"
      :alt="alt || '展览作品插画'"
      :loading="eager ? 'eager' : 'lazy'"
      @error="failed = true"
    />
    <img
      v-else
      :src="`/art/${variant}.svg`"
      :alt="decorative ? '' : '原创城市插画，示意封面'"
      :loading="eager ? 'eager' : 'lazy'"
    />
    <span v-if="!decorative && (!source || failed)" class="image-fallback-label">示意封面</span>
  </div>
</template>
