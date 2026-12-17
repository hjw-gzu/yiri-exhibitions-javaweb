<script setup>
import { computed, inject, onBeforeUnmount, onMounted, ref } from 'vue';
import { auth, request, statuses, dateRange } from '../api';
import ArtImage from '../components/ArtImage.vue';
import AsyncState from '../components/AsyncState.vue';
import ExhibitionFolio from '../components/ExhibitionFolio.vue';
import { usePrintDesk } from '../usePrintDesk';
import { useExhibitionTravel } from '../useExhibitionTravel';
import ExhibitionPromenade from '../components/ExhibitionPromenade.vue';
import { useArtworkDrift } from '../useArtworkDrift';
const { scene, visible } = usePrintDesk();
const assistantMount = inject('assistantMount');
const { openExhibition, openingId } = useExhibitionTravel();
const records = ref([]);
const catalogue = ref(null);
const searchInput = ref(null);
useArtworkDrift(catalogue, records);
const featured = ref([]);
const total = ref(0);
const page = ref(1);
const keyword = ref('');
const appliedKeyword = ref('');
const loading = ref(true);
const error = ref('');
const pages = computed(() => Math.max(1, Math.ceil(total.value / 6)));
let controller;
async function load(target = page.value) {
  controller?.abort();
  controller = new AbortController();
  const current = controller;
  loading.value = true;
  error.value = '';
  try {
    const query = new URLSearchParams({ page: target, pageSize: 6 });
    if (appliedKeyword.value) query.set('keyword', appliedKeyword.value);
    const data = await request('/public/exhibitions?' + query, { signal: current.signal });
    records.value = data.records;
    total.value = data.total;
    page.value = data.page;
    if (!featured.value.length && !appliedKeyword.value && data.records.length)
      featured.value = data.records;
  } catch (err) {
    if (err.name !== 'AbortError') error.value = err.message;
  } finally {
    if (current === controller) loading.value = false;
  }
}
function search() {
  appliedKeyword.value = keyword.value.trim();
  load(1);
}
function clearSearch() {
  keyword.value = '';
  searchInput.value?.focus();
  search();
}
onMounted(() => load());
onBeforeUnmount(() => controller?.abort());
</script>
<template>
  <section ref="scene" class="home-intro shell print-desk" :class="{ 'scene-visible': visible }">
    <div class="hero-grid">
      <div class="hero-copy">
        <div class="edition">
          <svg viewBox="0 0 22 22" width="22" height="22" aria-hidden="true">
            <path d="M11 0v22M0 11h22M3 3l16 16M3 19 19 3" fill="none" stroke="currentColor" stroke-width="3.6"/>
          </svg>
          城市微展览协同平台
        </div>
        <h1>
          <span class="hero-line">一场小展览，<svg class="shine" viewBox="0 0 92 82" aria-hidden="true">
          <path d="M36 3Q39 33 68 37Q39 42 36 74Q31 42 4 37Q32 33 36 3Z" fill="var(--sky)" stroke="black" stroke-width="3.6" stroke-linejoin="round"/>
          <path d="M77 38Q78 53 91 55Q78 58 77 72Q74 58 63 55Q74 53 77 38Z" fill="#0a0a0a" />
          </svg></span>
          <span class="hero-line">一些<em>新相遇<svg viewBox="0 0 256 23" preserveAspectRatio="none" aria-hidden="true"><path d="M3 15Q125 -3 252 9Q156 8 69 21" fill="none" stroke="black" stroke-linecap="round" stroke-linejoin="round" stroke-width="5"/></svg></em>。</span>
        </h1>
        <p class="hero-text">
          在书店的一面墙，咖啡馆的转角，
          <br />
          让值得被看见的作品，走进城市的日常。
        </p>
        <svg class="ink-arrow" viewBox="0 0 154 94" aria-hidden="true">
          <path d="M4 73C41 91 98 32 62 29C34 26 56 112 144 12M110 21L145 10 141 44" fill="none" stroke="black" stroke-linecap="round" stroke-linejoin="round" stroke-width="4.5"/>
        </svg>
        <div class="cover-actions">
          <RouterLink class="btn launch-project" to="/studio?start=1">{{ {PROVIDER:'我要参展',STAFF:'现场执行',ADMIN:'场地管理'}[auth.user?.role] || '我要策展' }} <span aria-hidden="true">↗</span></RouterLink>
          <RouterLink class="text-link" to="/#exhibitions">展览目录 <span aria-hidden="true">↗</span></RouterLink>
          <RouterLink v-if="featured.length > 2" class="text-link promenade-shortcut" to="/#exhibition-promenade">翻阅长卷 <span aria-hidden="true">↓</span></RouterLink>
        </div>
        <div ref="assistantMount" class="editor-assistant-slot"></div>
      </div>
      <ExhibitionFolio v-if="loading || featured.length" :exhibitions="featured" />
    </div>
  </section>
  <div id="exhibition-promenade"><ExhibitionPromenade v-if="featured.length > 2" :exhibitions="featured" /></div>
  <section ref="catalogue" class="exhibitions-section shell" id="exhibitions">
    <div class="catalogue-toolbar">
      <div class="catalogue-title">
        <h2>展览目录</h2>
        <span class="section-aside" role="status">
          <template v-if="!loading && !error">{{ appliedKeyword ? '匹配到' : '共' }} {{ total }} 场展览</template>
        </span>
      </div>
      <form class="search-form" @submit.prevent="search">
        <label class="sr-only" for="exhibition-search">搜索展览主题</label>
        <input
          id="exhibition-search"
          ref="searchInput"
          v-model="keyword"
          placeholder="搜索你感兴趣的展览主题"
          maxlength="100"
        />
        <button v-if="appliedKeyword" type="button" class="reset-search" @click="clearSearch">清除</button>
        <button type="submit" aria-label="搜索展览" :disabled="loading">
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <circle cx="10.5" cy="10.5" r="6.5" />
            <path d="m16 16 5 5" />
          </svg>
        </button>
      </form>
    </div>
    <AsyncState
      :loading="loading"
      :error="error"
      :empty="!records.length"
      empty-title="没有找到符合条件的展览"
      empty-text="试着换个关键词，或稍后回来看看新展览。"
      @retry="load()"
    >
      <TransitionGroup name="catalogue" tag="div" class="exhibition-grid" appear>
        <a
          v-for="(item, index) in records"
          :key="item.id"
          :href="`/exhibitions/${item.id}`"
          class="exhibition-card" v-reveal="index % 3"
          :aria-busy="openingId === item.id || undefined"
          @click="openExhibition($event, item)"
        >
          <div class="exhibition-image">
            <ArtImage
              :path="item.coverUrl"
              :alt="`${item.title}展览封面`"
              :variant="index % 2 ? 'window' : 'city'"
            />
          </div>
          <div class="card-overline">
            <span class="status" :data-status="item.status">
              {{ statuses[item.status] || item.status }}
            </span>
            <span>{{ item.city }}</span>
          </div>
          <h3>{{ item.title }}</h3>
          <p>
            {{ item.venueName }}
            <span class="middle-dot">·</span>
            {{ item.artworkCount }} 件展览作品
          </p>
          <div class="card-bottom">
            <span>{{ dateRange(item.openingDate, item.closingDate) }}</span>
            <span class="catalogue-link">查看展览 <span aria-hidden="true">↗</span></span>
          </div>
        </a>
      </TransitionGroup>
      <div class="pagination" v-if="pages > 1">
        <button class="text-button" :disabled="page <= 1" @click="load(page - 1)">← 上一页</button>
        <span>{{ page }} / {{ pages }}</span>
        <button class="text-button" :disabled="page >= pages" @click="load(page + 1)">
          下一页 →
        </button>
      </div>
    </AsyncState>
  </section>
  <section class="about-section" id="about">
    <div class="shell about-grid">
      <div class="about-title">
        <h2>
          展览很小，
          <br />
          每一步都
          <span>值得认真。</span>
        </h2>
        <p>
          一日策展关注独立策展人与小型艺术空间，
          <br />
          也关注作品从出发到归还的每个细节。
        </p>
        <RouterLink class="text-link" to="/workspace">
          进入你的策展工作台
          <span aria-hidden="true">↗</span>
        </RouterLink>
      </div>
      <div class="about-steps">
        <article>
          <span>01</span>
          <div>
            <h3>让作品找到空间</h3>
            <p>从真实的作品和实体展品出发，为合适的主题，寻找合适的展示位置。</p>
          </div>
        </article>
        <article>
          <span>02</span>
          <div>
            <h3>让协作有据可循</h3>
            <p>策展、借展、现场交接，各自的责任与进度在同一条记录里清晰可见。</p>
          </div>
        </article>
        <article>
          <span>03</span>
          <div>
            <h3>让归途同样重要</h3>
            <p>展出结束之后，实物的状况、处理与归还仍然值得被认真记录。</p>
          </div>
        </article>
      </div>
    </div>
  </section>
</template>
<style scoped>
.print-desk .hero-copy { min-width: 0; }
.print-desk .hero-copy h1 {
  font-size: clamp(50px, 5.15vw, 82px); line-height: 1.16; font-weight: 400;
}
.print-desk .hero-line + .hero-line { margin: .13em 0 0 .45em; }
.print-desk .hero-text { margin: 24px 0 22px; color: var(--muted); line-height: 1.85; }
.cover-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 10px 26px; }
.cover-actions .btn { background: #334d40; gap: 1.6em; }
.cover-actions .text-link { padding-block: 7px; }
.editor-assistant-slot { max-width: 430px; margin-top: clamp(24px, 4vh, 46px); }
.exhibitions-section .section-heading { align-items: baseline; }
.exhibitions-section .section-aside { font-variant-numeric: tabular-nums; }
.reset-search { white-space: nowrap; color: var(--accent); }
@media (min-width: 720px) and (max-width: 999px), (min-width: 1000px) and (max-height: 649px) {
  .home-intro .hero-grid { grid-template-columns: minmax(0,.9fr) minmax(0,1.1fr); gap: 26px; padding-block: 42px; }
  .print-desk .hero-copy h1 { font-size: clamp(44px, 5vw, 60px); }
}
@media (max-width: 719px) {
  .home-intro .hero-grid { display: grid; grid-template-columns: minmax(0,1fr); padding: 24px 0 30px; gap: 8px; }
  .print-desk .hero-copy { display: grid; grid-template-columns: minmax(0,1fr) auto; align-items: center; column-gap: 12px; }
  .print-desk .hero-copy h1 { font-size: clamp(32px, 8.9vw, 52px); }
  .print-desk .hero-line + .hero-line { margin: .14em 0 0 .18em; }
  .print-desk .hero-text { grid-column: 1; font-size: 14px; margin: 12px 0 15px; }
  .editor-assistant-slot { grid-column: 2; grid-row: 1 / 3; margin: 0; align-self: center; }
  .cover-actions { grid-column: 1 / -1; }
}
</style>
