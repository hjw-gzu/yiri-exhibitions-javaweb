<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import ArtImage from './ArtImage.vue';
import { useExhibitionTravel } from '../useExhibitionTravel';

const props = defineProps({ exhibitions: { type: Array, default: () => [] } });
const { openExhibition, openingId } = useExhibitionTravel();
const scene = ref(null), pin = ref(null), windowEl = ref(null), track = ref(null);
const current = ref(0), linked = ref(false);
let desktop, preference, observer, frame = 0, travel = 0, distance = 1000;
const clamp = value => Math.max(0, Math.min(1, value));

function update() {
  frame = 0;
  if (!scene.value || !track.value) return;
  linked.value = desktop.matches && !preference.matches;
  if (!linked.value) {
    track.value.style.removeProperty('transform');
    track.value.querySelectorAll('.promenade-frame').forEach(item => item.style.removeProperty('--frame-turn'));
    return;
  }
  const rect = scene.value.getBoundingClientRect();
  const progress = clamp((114 - rect.top) / Math.max(1, rect.height - pin.value.offsetHeight));
  const offset = progress * travel;
  track.value.style.transform = `translate3d(${-offset.toFixed(2)}px,0,0)`;
  scene.value.style.setProperty('--promenade-progress', progress.toFixed(4));
  current.value = Math.round(progress * (props.exhibitions.length - 1));
  for (const item of track.value.children) {
    const relative = Math.max(-1, Math.min(1, (item.offsetLeft - offset) / windowEl.value.clientWidth));
    item.style.setProperty('--frame-turn', `${(relative * 3).toFixed(2)}deg`);
  }
}
function schedule() { if (!frame && !document.hidden) frame = requestAnimationFrame(update); }
function measure() {
  if (!windowEl.value || !track.value) return;
  const nextLinked = desktop.matches && !preference.matches;
  if (nextLinked !== linked.value) windowEl.value.scrollLeft = 0;
  linked.value = nextLinked;
  travel = Math.max(0, track.value.scrollWidth - windowEl.value.clientWidth);
  distance = Math.max(800, Math.min(1350, travel * .6));
  scene.value.style.setProperty('--promenade-distance', `${distance}px`);
  schedule();
}
function browse(index, event) {
  const next = Math.max(0, Math.min(props.exhibitions.length - 1, index));
  const instant = event?.detail === 0 || preference.matches;
  if (linked.value) {
    const rect = scene.value.getBoundingClientRect();
    const length = rect.height - pin.value.offsetHeight;
    scrollTo({ top: rect.top + scrollY - 114 + length * next / Math.max(1, props.exhibitions.length - 1), behavior: instant ? 'instant' : 'smooth' });
  } else {
    const item = track.value.children[next];
    windowEl.value.scrollTo({ left: item.offsetLeft, behavior: instant ? 'instant' : 'smooth' });
    current.value = next;
  }
}
function freeScroll() {
  if (!linked.value && track.value?.children.length) {
    const first = track.value.children[0];
    const stride = track.value.children[1] ? track.value.children[1].offsetLeft - first.offsetLeft : first.offsetWidth;
    current.value = windowEl.value.scrollLeft >= travel - 2 ? props.exhibitions.length - 1 :
      Math.max(0, Math.min(props.exhibitions.length - 1, Math.round(windowEl.value.scrollLeft / Math.max(1, stride))));
    scene.value.style.setProperty('--promenade-progress', (windowEl.value.scrollLeft / Math.max(1, travel)).toFixed(4));
  }
}
watch(() => props.exhibitions, async () => { await nextTick(); measure(); });
onMounted(() => {
  desktop = matchMedia('(min-width: 1000px) and (min-height: 700px)');
  preference = matchMedia('(prefers-reduced-motion: reduce)');
  desktop.addEventListener('change', measure); preference.addEventListener('change', measure);
  window.addEventListener('scroll', schedule, { passive: true });
  window.addEventListener('resize', measure, { passive: true });
  observer = new ResizeObserver(measure); observer.observe(windowEl.value); measure();
});
onBeforeUnmount(() => {
  cancelAnimationFrame(frame); observer?.disconnect();
  desktop?.removeEventListener('change', measure); preference?.removeEventListener('change', measure);
  window.removeEventListener('scroll', schedule); window.removeEventListener('resize', measure);
});
</script>

<template>
  <section ref="scene" class="exhibition-promenade" :data-scroll-gallery="linked ? 'on' : 'off'" aria-labelledby="promenade-title">
    <div ref="pin" class="promenade-pin shell">
      <div class="promenade-heading">
        <div>
          <h2 id="promenade-title">把目光，交给作品。</h2>
          <p>{{ linked ? '向下滚动，沿着长卷遇见不同的展览。' : '左右翻阅，沿着长卷遇见不同的展览。' }}</p>
        </div>
        <div class="promenade-navigation">
          <span class="promenade-page">{{ String(current + 1).padStart(2, '0') }}<span> / {{ String(exhibitions.length).padStart(2, '0') }}</span></span>
          <button type="button" aria-label="长卷上一场展览" :disabled="current <= 0" @click="browse(current - 1, $event)"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M19 12H5m6-6-6 6 6 6" /></svg></button>
          <button type="button" aria-label="长卷下一场展览" :disabled="current >= exhibitions.length - 1" @click="browse(current + 1, $event)"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14m-6-6 6 6-6 6" /></svg></button>
        </div>
      </div>
      <div ref="windowEl" class="promenade-window" @scroll.passive="freeScroll">
        <div ref="track" class="promenade-track" role="list" aria-label="展览长卷">
          <article v-for="(item, position) in exhibitions" :key="item.id" class="promenade-frame" :class="{ 'promenade-current': current === position }" :style="{ '--frame-layer': current === position ? exhibitions.length + 1 : position }" role="listitem">
            <a class="promenade-link" :href="`/exhibitions/${item.id}`" :tabindex="linked && current !== position ? -1 : 0"
              :aria-busy="openingId === item.id || undefined" @click="openExhibition($event, item)">
              <div class="promenade-image"><ArtImage :path="item.coverUrl" :alt="`${item.title}展览封面`" /></div>
              <div class="promenade-caption"><h3>{{ item.title.split(' · ')[0] }}</h3><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 18 18 6M6 6h12v12" /></svg></div>
              <p>{{ item.venueName }}<span>{{ item.artworkCount }} 件作品</span></p>
            </a>
          </article>
        </div>
      </div>
      <div class="promenade-reading-line" aria-hidden="true"><span /></div>
      <a class="promenade-skip text-link" href="#exhibitions">继续查看展览目录 <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 4v16m-6-6 6 6 6-6" /></svg></a>
    </div>
  </section>
</template>
