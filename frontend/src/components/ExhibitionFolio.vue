<script setup>
import { computed, nextTick, ref, watch } from 'vue';
import ArtImage from './ArtImage.vue';
import { mediaUrl } from '../api';
import { useExhibitionTravel } from '../useExhibitionTravel';
import { useFolioPlayback } from '../useFolioPlayback';

const { openExhibition, openingId } = useExhibitionTravel();

const props = defineProps({ exhibitions: { type: Array, default: () => [] } });
const index = ref(0);
const { playbackRoot, enabled, hovered, focused, running, allowed } = useFolioPlayback(
  index, computed(() => props.exhibitions.length), () => select(index.value + 1, null, true));
const instant = ref(false);
const thumbnails = ref(null);
const selected = computed(() => props.exhibitions[index.value]);
const companions = computed(() => props.exhibitions.length > 2
  ? [1, 2, 3].filter(offset => offset < props.exhibitions.length).map(offset => ({ ...props.exhibitions[(index.value + offset) % props.exhibitions.length], offset })) : []);
watch(() => props.exhibitions, () => { index.value = 0; });
function togglePlayback() {
  enabled.value = !enabled.value;
  if (enabled.value) focused.value = false;
}
async function select(next, event, automatic = false) {
  if (!automatic) enabled.value = false;
  instant.value = event?.detail === 0;
  index.value = (next + props.exhibitions.length) % props.exhibitions.length;
  await nextTick();
  const rail = thumbnails.value;
  const button = rail?.children[index.value];
  if (button && (button.offsetLeft < rail.scrollLeft || button.offsetLeft + button.offsetWidth > rail.scrollLeft + rail.clientWidth)) {
    rail.scrollTo({ left: button.offsetLeft - rail.offsetLeft - rail.clientWidth / 2 + button.offsetWidth / 2,
      behavior: instant.value || matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth' });
  }
}
</script>

<template>
  <div ref="playbackRoot" class="hero-visual exhibition-folio" :class="{ 'folio-instant': instant }" aria-label="翻阅公开展览"
    @pointerenter="hovered = $event.pointerType === 'mouse'" @pointerleave="hovered = false"
    @focusin="focused = true" @focusout="focused = $event.currentTarget.contains($event.relatedTarget)">
    <div class="folio-stage">
      <button v-for="item in companions" :key="item.offset" type="button" class="folio-companion" :class="`folio-companion-${item.offset}`" :aria-label="`展开${item.title}的封面`" @click="select(index + item.offset, $event)">
        <img :src="mediaUrl(item.coverUrl)" alt="" />
        <span>{{ item.title.split(' · ')[0] }}</span>
      </button>
      <div class="folio-sheets">
      <div class="hero-image-wrap">
        <Transition name="folio-page">
          <a v-if="selected" :key="selected.id" class="folio-page" :href="`/exhibitions/${selected.id}`" :aria-label="`走进${selected.title}`" :aria-busy="openingId === selected.id || undefined" @click="openExhibition($event, selected)">
            <ArtImage :path="selected.coverUrl" :alt="`${selected.title}展览封面`" eager />
          </a>
          <ArtImage v-else class="folio-placeholder" alt="正在整理展览封面" eager />
        </Transition>
        <div class="image-corner" aria-hidden="true">一日<br />一展</div>
      </div>
      </div>
    </div>
    <div class="floating-caption" :aria-live="enabled && allowed ? 'off' : 'polite'" aria-atomic="true">
      <h2>{{ selected?.title || '把日常，挂在墙上。' }}</h2>
      <p>{{ selected ? `${selected.city} · ${selected.venueName}` : '在小小的空间里，发现新的视角。' }}</p>
      <a v-if="selected" :href="`/exhibitions/${selected.id}`" class="circle-link" :aria-label="`查看${selected.title}`" :aria-busy="openingId === selected.id || undefined" @click="openExhibition($event, selected)">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 18 18 6M6 6h12v12" /></svg>
      </a>
    </div>
    <div v-if="exhibitions.length > 1" class="folio-controls">
      <div ref="thumbnails" class="folio-thumbnails" role="group" aria-label="选择展览封面">
        <button v-for="(item, position) in exhibitions" :key="item.id" type="button" :aria-label="`翻阅${item.title}`" :aria-pressed="index === position" @click="select(position, $event)">
          <img :src="mediaUrl(item.coverUrl)" alt="" loading="lazy" />
        </button>
      </div>
      <span class="folio-page-number" aria-label="当前展览页码">{{ String(index + 1).padStart(2, '0') }}<span> / {{ String(exhibitions.length).padStart(2, '0') }}</span></span>
      <div class="folio-arrows">
        <button type="button" aria-label="翻阅上一场展览" @click="select(index - 1, $event)"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M19 12H5m6-6-6 6 6 6" /></svg></button>
        <button type="button" aria-label="翻阅下一场展览" @click="select(index + 1, $event)"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14m-6-6 6 6-6 6" /></svg></button>
      </div>
    </div>
    <div v-if="exhibitions.length > 1" class="folio-playback">
      <button v-if="allowed" type="button" :aria-label="enabled ? '暂停自动翻阅' : '开启自动翻阅'" :aria-pressed="enabled" @click="togglePlayback">
        <svg v-if="enabled" viewBox="0 0 20 20" aria-hidden="true"><path d="M7 4v12M13 4v12" /></svg>
        <svg v-else viewBox="0 0 20 20" aria-hidden="true"><path d="m6 4 9 6-9 6Z" /></svg>
        {{ enabled ? '自动翻阅' : '手动翻阅' }}
      </button>
      <span v-else>手动翻阅</span>
      <span class="folio-playback-meter" aria-hidden="true"><i v-if="running" :key="index" /></span>
      <span class="folio-playback-hint">{{ enabled && allowed ? '停留时，慢慢看' : '按自己的节奏看展' }}</span>
    </div>
  </div>
</template>
