<script setup>
import { ref } from 'vue';
import ArtImage from './ArtImage.vue';
defineProps({ work: { type: Object, required: true } });
const viewer = ref(null);
</script>
<template>
  <button type="button" class="artwork-open" :aria-label="`查看《${work.title}》大图`" @click="viewer.showModal()">
    <ArtImage :path="work.promoUrl" :alt="`${work.title}，${work.authorName}`" />
    <span class="artwork-open-label">查看大图</span>
  </button>
  <dialog ref="viewer" class="artwork-viewer" :aria-label="work.title" @click="event => { if (event.target === viewer) viewer.close(); }">
    <div class="artwork-viewer-heading">
      <h2>{{ work.title }}</h2>
      <button type="button" class="btn outline small" autofocus @click="viewer.close()">关闭大图</button>
    </div>
    <ArtImage :path="work.promoUrl" :alt="`${work.title}，${work.authorName}`" eager />
    <p>{{ work.authorName }}</p>
    <p v-if="work.sourceCredit" class="source-credit">{{ work.sourceCredit }}</p>
    <a v-if="work.sourceUrl?.startsWith('https://')" :href="work.sourceUrl" target="_blank" rel="noopener noreferrer" class="text-link">查看原馆藏记录（新窗口）</a>
  </dialog>
</template>
