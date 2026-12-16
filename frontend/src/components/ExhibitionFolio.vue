<script setup>
import { computed, nextTick, ref, watch } from 'vue';
import ArtImage from './ArtImage.vue';
import { dateRange, mediaUrl } from '../api';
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
    rail.scrollTo({ left: button.offsetLeft - (rail.clientWidth - button.offsetWidth) / 2,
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
        <Transition v-if="selected" name="folio-page">
          <a :key="selected.id" class="folio-page" :href="`/exhibitions/${selected.id}`" :aria-label="`走进${selected.title}`" :aria-busy="openingId === selected.id || undefined" @click="openExhibition($event, selected)">
            <ArtImage :path="selected.coverUrl" :alt="`${selected.title}展览封面`" eager />
          </a>
        </Transition>
        <div v-else class="cover-loading" aria-hidden="true"></div>
        
      </div>
      </div>
      <time v-if="selected?.openingDate" class="cover-date" :datetime="selected.openingDate" :aria-label="selected.openingDate + ' 开幕'">
          <svg viewBox="0 0 120 120" aria-hidden="true">
            <path d="M60 3L71 15 85 9 89 25 105 25 103 42 117 50 107 62 116 76 100 82 101 100 84 98 78 114 63 106 51 118 42 103 26 108 24 91 8 88 14 72 2 62 15 50 7 35 24 31 26 14 42 19Z" fill="var(--surface)" stroke="black" stroke-width="3.4" stroke-linejoin="round"/>
          </svg>
          <small>{{ Number(selected.openingDate.slice(5, 7)) }} 月开幕</small>
          <b>{{ selected.openingDate.slice(8, 10) }}</b>
        </time>
    </div>
    <div class="floating-caption" :aria-live="enabled && allowed ? 'off' : 'polite'" aria-atomic="true">
      <h2 v-if="selected">{{ selected.title }}</h2>
      <p v-if="selected" class="cover-facts"><span>{{ selected.city }} · {{ selected.venueName }}</span><span>{{ dateRange(selected.openingDate, selected.closingDate) }}</span></p>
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
    </div>
  </div>
</template>
<style scoped>
.folio-sheets { background: #fcfaf3; padding: clamp(7px, .8vw, 13px); box-shadow: none; }
.cover-loading { position: absolute; inset: 0; background: #e8e5d9; }
.cover-date {
  position: absolute; inset: 0 clamp(12px, 2vw, 28px) auto auto;
  pointer-events: none; display: grid; justify-items: center; padding: 8px 10px 7px;
  background: #98412f; color: #fff9ec; font-variant-numeric: tabular-nums;
}
.cover-date small { font-size: 12px; }
.cover-date b { font: 400 clamp(26px, 3vw, 39px)/1.05 Georgia, var(--serif); }
.exhibition-folio .floating-caption { margin: 0; min-height: 0; padding: 15px 54px 16px 0; background: transparent; }
.cover-facts { display: flex; flex-wrap: wrap; gap: .25em 1.4em; font-variant-numeric: tabular-nums; }
.exhibition-folio .folio-controls { margin-top: 7px; }
.folio-thumbnails { position: relative; }
.exhibition-folio .folio-playback { margin-top: 0; }
@media (max-width: 620px) {
  .exhibition-folio .floating-caption { padding-top: 10px; }
  .cover-facts { display: grid; }
  .cover-date { padding: 5px 8px; }
}
</style>
