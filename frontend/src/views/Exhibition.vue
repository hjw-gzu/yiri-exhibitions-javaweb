<script setup>
import { inject, nextTick, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import { request, statuses, dateRange, auth } from '../api';
import ArtImage from '../components/ArtImage.vue';
import AsyncState from '../components/AsyncState.vue';
import ArtworkFigure from '../components/ArtworkFigure.vue';
import IllustratedAction from '../components/IllustratedAction.vue';
import { takePublicExhibition } from '../publicExhibitionTransfer';
const route = useRoute();
const askXiaoyi = inject('askXiaoyi');
const exhibition = ref(null);
const loading = ref(true);
const error = ref('');
let controller;
async function load() {
  controller?.abort();
  controller = new AbortController();
  const current = controller;
  loading.value = true;
  error.value = '';
  try {
    exhibition.value = takePublicExhibition(route.params.id) || await request('/public/exhibitions/' + route.params.id, {
      signal: current.signal,
    });
  } catch (err) {
    if (err.name !== 'AbortError')
      error.value = err.status === 404 ? '这场展览尚未公开，或已不再可见。' : err.message;
  } finally {
    if (current === controller) {
      loading.value = false;
      await nextTick();
      if (/^#artwork-[0-9]+$/.test(route.hash)) document.getElementById(route.hash.slice(1))?.scrollIntoView({block:'center'});
      const page = document.querySelector('.detail-page');
      if (page && document.activeElement === page) page.querySelector('h1')?.focus({ preventScroll: true });
    }
  }
}
watch(() => route.params.id, load, { immediate: true });
onBeforeUnmount(() => controller?.abort());
</script>
<template>
  <div class="detail-page shell" tabindex="-1" aria-label="展览详情">
    <RouterLink class="back-link" to="/#exhibitions">← 返回展览</RouterLink>
    <AsyncState :loading="loading" :error="error" @retry="load">
      <template v-if="exhibition">
        <header class="exhibition-lead">
          <div class="detail-title">
            <div class="title-index">
              <span class="status" :data-status="exhibition.status">{{ statuses[exhibition.status] || exhibition.status }}</span>
              <span v-if="exhibition.code" class="exhibition-code" :aria-label="`展览编号 ${exhibition.code}`">{{ exhibition.code }}</span>
            </div>
            <h1 tabindex="-1">{{ exhibition.title }}</h1>
            <dl class="detail-meta">
              <div>
                <dt>展期</dt>
                <dd>{{ dateRange(exhibition.openingDate, exhibition.closingDate) }}</dd>
              </div>
              <div>
                <dt>空间</dt>
                <dd>
                  {{ [exhibition.city, exhibition.venueName].filter(Boolean).join(' · ') }}
                  <small v-if="exhibition.address">{{ exhibition.address }}</small>
                </dd>
              </div>
            </dl>
            <a v-if="exhibition.artworks?.length" href="#exhibition-artworks" class="contents-link">
              查看 {{ exhibition.artworks.length }} 件公开作品 <span aria-hidden="true">↓</span>
            </a>
          </div>
          <div class="detail-cover">
            <ArtImage :path="exhibition.coverUrl" :alt="`${exhibition.title}展览封面`" eager />
          </div>
        </header>
        <section class="curatorial-note" aria-labelledby="curatorial-title">
          <h2 id="curatorial-title">策展手记</h2>
          <p>{{ exhibition.introduction || '策展介绍正在整理中。' }}</p>
        </section>
        <div id="exhibition-artworks" tabindex="-1" class="section-heading catalogue-heading">
          <h2>作品图录</h2>
          <span class="section-aside">{{ exhibition.artworks?.length || 0 }} 件已公开作品</span>
        </div>
        <AsyncState
          :empty="!exhibition.artworks?.length"
          empty-title="作品清单正在准备"
          empty-text="作品完成借展与公开授权后，会在这里与你相遇。"
        >
          <div class="works-grid">
            <article
              v-for="(work, index) in exhibition.artworks"
              :key="`${work.id}-${index}`"
              :id="'artwork-' + work.id" class="work-card" v-reveal
              :class="{ 'opening-plate': !index && exhibition.artworks.length % 2 === 1 }"
            >
              <div class="work-image">
                <ArtworkFigure :work="work" />
              </div>
              <div class="work-label">
                <div>
                  <h3>{{ work.title }}</h3>
                  <p>
                    {{ work.authorName }}
                    <span>· {{ { PHOTOGRAPHY: '摄影', ILLUSTRATION: '插画', PAINTING: '绘画' }[work.category] || work.category }}</span>
                  </p>
                </div>
                <span class="work-number" :aria-label="`图版 ${index + 1}`">{{ String(index + 1).padStart(2, '0') }}</span>
              </div>
              <button class="work-ask" @click="askXiaoyi({ promptText: '这场展的《' + work.title + '》有哪些图录信息？' })">问小一这件作品 ↗</button>
              <p class="work-dimensions">{{ work.widthMm }} × {{ work.heightMm }} mm · 登记展件尺寸</p>
              <p v-if="work.sourceCredit" class="source-credit">{{ work.sourceCredit }}</p>
              <a v-if="work.sourceUrl?.startsWith('https://')" class="source-link" :href="work.sourceUrl" target="_blank" rel="noopener noreferrer">馆藏来源 ↗</a>
            </article>
          </div>
        </AsyncState>
        <div class="detail-closing">
          <div>
            <h2>{{ exhibition.status === 'COLLECTING' && (!auth.user || auth.user.role === 'PROVIDER') ? '本展正在征集作品' : (auth.user ? '我的策展工作台' : '参与下一场展览') }}</h2>
          </div>
          <IllustratedAction
            v-if="exhibition.status === 'COLLECTING' && (!auth.user || auth.user.role === 'PROVIDER')"
            :to="{ path: '/studio', query: { show: exhibition.id } }"
            image="/art/city-scenes/window.jpg" label="申请参加本展 ↗" description="选择你的作品与实物，提交借展申请"
          />
          <IllustratedAction v-else :to="auth.user ? '/workspace' : '/register'"
            :label="auth.user ? '前往我的工作台 ↗' : '成为作品提供者 ↗'" />
        </div>
      </template>
    </AsyncState>
  </div>
</template>

<style scoped>
.back-link { margin-bottom: 14px; }
.exhibition-lead {
  display: grid;
  grid-template-columns: minmax(0, .82fr) minmax(0, 1.18fr);
  align-items: center;
  gap: clamp(28px, 5vw, 90px);
  padding-block: clamp(20px, 3vw, 45px);
  border-top: 1px solid var(--ink);
}
.detail-title {
  display: grid;
  justify-content: stretch;
  align-items: start;
  gap: 0;
  margin: 0;
  min-width: 0;
}
.title-index { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.title-index .status { margin: 0; }
.exhibition-code {
  font-size: .75rem;
  color: var(--muted);
  font-variant-numeric: tabular-nums;
  letter-spacing: .075em;
  overflow-wrap: anywhere;
}
.detail-title h1 {
  margin: clamp(16px, 2.3vw, 36px) 0;
  font: 500 clamp(2.4rem, 3.8vw, 4.45rem)/1.24 var(--serif);
  letter-spacing: -.055em;
  word-break: keep-all;
  overflow-wrap: anywhere;
}
.detail-meta {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 12px;
  padding: 16px 0;
  margin: 0;
  border-block: 1px solid var(--line);
}
.detail-meta > div,
.detail-meta > div:first-child,
.detail-meta > div:last-child {
  display: grid;
  grid-template-columns: 2.6em minmax(0, 1fr);
  gap: 12px;
  padding: 0;
  border: 0;
}
.detail-meta dt, .detail-meta dd { font-size: .875rem; line-height: 1.65; margin: 0; }
.detail-meta dd { font-variant-numeric: tabular-nums; overflow-wrap: anywhere; }
.detail-meta dd small { margin-top: 2px; font-size: .8125rem; }
.contents-link {
  display: inline-flex;
  align-items: center;
  justify-self: start;
  gap: 14px;
  padding: 11px 0;
  min-height: 44px;
  color: var(--accent);
  font-size: .875rem;
  font-weight: 600;
}
.contents-link span { border-bottom: 1px solid currentColor; line-height: 1; }
.detail-page .detail-cover {
  isolation: isolate;
  height: auto;
  aspect-ratio: 1.45;
  padding: clamp(16px, 2.6vw, 42px);
  background: #e7dfca;
  border: 1px solid #c9c0ac;
}
.detail-cover::before,
.detail-cover::after {
  content: "";
  position: absolute;
  pointer-events: none;
}
.detail-cover::before {
  inset: 6px -6px -6px 6px;
  border: 1px solid #b7b29e;
  border-top: 0;
  border-left: 0;
}
.detail-cover::after {
  inset: -1px auto auto clamp(30px, 4vw, 70px);
  width: 20px;
  height: clamp(22px, 3vw, 40px);
  background: #ab4937;
  clip-path: polygon(0 0,100% 0,100% 100%,50% 80%,0 100%);
}
.detail-cover > .art-image { width: 100%; height: 100%; background: transparent; }
.detail-page .detail-cover :deep(img) { object-fit: contain; object-position: center; }
.curatorial-note {
  grid-template-columns: minmax(150px, .38fr) minmax(0, 1fr);
  gap: clamp(22px, 6vw, 86px);
  padding: clamp(24px, 3.4vw, 52px);
  margin-block: 15px clamp(40px, 5vw, 72px);
  background: #e9ece3;
  border-top: 2px solid #5c705c;
}
.curatorial-note h2 { font: 500 clamp(1.5rem, 2.3vw, 2rem)/1.4 var(--serif); margin: 0; }
.curatorial-note > p { margin: 0; max-width: 52em; color: #394638; font-size: 1rem; line-height: 1.95; white-space: pre-line; overflow-wrap: anywhere; }
.catalogue-heading { margin: 0 0 22px; padding: 15px 0 0; border-top: 1px solid var(--ink); scroll-margin-top: 112px; }
.catalogue-heading h2 { margin: 0; font: 500 clamp(1.8rem, 3.4vw, 3.25rem)/1.25 var(--serif); }
.works-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: clamp(28px, 4vw, 62px) clamp(20px, 3vw, 46px); }
.work-card { overflow-wrap: anywhere; }
.work-image {
  height: auto;
  aspect-ratio: 1.5;
  min-width: 0;
  padding: clamp(15px, 2.8vw, 42px);
  background: #e5e7dd;
  border: 1px solid #d6d9ca;
}
.work-card:nth-child(even) .work-image { background: #ebe2d4; border-color: #dfd5c7; }
.work-label { margin-top: 14px; }
.work-label h3 { font-size: clamp(1.2rem, 1.8vw, 1.6rem); line-height: 1.45; }
.work-number { font: italic 1.35rem/1.1 Georgia, serif; color: #7a473a; }
.work-card :deep(.artwork-open-label) {
  bottom: 3px;
  right: 3px;
  padding: 5px 9px;
  border: 1px solid var(--line);
  font-size: .8125rem;
}
@media (min-width: 760px) {
  .opening-plate {
    display: grid;
    grid-column: 1 / -1;
    grid-template-columns: minmax(0, 1.35fr) minmax(0, .65fr);
    grid-template-rows: 1fr auto auto auto auto 1fr;
    align-items: start;
    column-gap: clamp(28px, 4vw, 72px);
    padding-block: 6px 28px;
    border-bottom: 1px solid var(--line);
  }
  .opening-plate .work-image {
    grid-column: 1;
    grid-row: 1 / 7;
    width: 100%;
    background: #dce2d4;
  }
  .opening-plate > :not(.work-image) { grid-column: 2; }
  .opening-plate .work-label { grid-row: 2; margin: 0; padding-top: 12px; border-top: 1px solid var(--control-line); }
  .opening-plate .work-dimensions { grid-row: 3; }
  .opening-plate .source-credit { grid-row: 4; }
  .opening-plate .source-link { grid-row: 5; justify-self: start; }
  .opening-plate .work-label h3 { font-size: clamp(1.55rem, 2.5vw, 2.4rem); }
}
@media (max-width: 759px) {
  .detail-page { padding-top: 14px; }
  .back-link { margin-bottom: 6px; }
  .exhibition-lead { grid-template-columns: minmax(0, 1fr); gap: 13px; padding: 16px 0 0; }
  .detail-title { display: contents; }
  .title-index { grid-row: 1; }
  .detail-title h1 { grid-row: 2; margin: 0; font-size: clamp(2rem, 6.5vw, 3.4rem); }
  .detail-page .detail-cover { grid-row: 3; margin: 1px 6px 7px 0; aspect-ratio: 1.55; }
  .detail-meta { grid-row: 4; }
  .contents-link { grid-row: 5; padding-block: 5px; }
  .curatorial-note { grid-template-columns: minmax(0, 1fr); gap: 10px; padding: 19px; margin-top: 16px; }
  .curatorial-note > p { font-size: .9375rem; }
}
@media (max-width: 600px) {
  .works-grid { grid-template-columns: minmax(0, 1fr); }
  .work-image { aspect-ratio: 1.22; }
}
@media (hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference) {
  .contents-link span { transition: transform .18s ease-out; }
  .contents-link:hover span { transform: translateY(3px); }
  .work-card :deep(.artwork-open > .art-image) { transition: transform .28s var(--ease-ui); }
  .work-card :deep(.artwork-open:hover > .art-image) { transform: translateY(-3px); }
}
@supports (animation-timeline: view()) {
  @media (prefers-reduced-motion: no-preference) {
    .work-image {
      animation: print-mount linear both;
      animation-timeline: view();
      animation-range: entry 0% entry 80%;
    }
    @keyframes print-mount { from { translate: 0 12px; } to { translate: 0 0; } }
  }
}
</style>
