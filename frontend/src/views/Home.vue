<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { request, statuses, dateRange } from '../api';
import ArtImage from '../components/ArtImage.vue';
import AsyncState from '../components/AsyncState.vue';
const records = ref([]);
const featured = ref(null);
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
    if (!featured.value && !appliedKeyword.value && data.records.length)
      featured.value = data.records[0];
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
onMounted(() => load());
onBeforeUnmount(() => controller?.abort());
</script>
<template>
  <section class="home-intro shell">
    <div class="intro-line">
      <span>
        <i class="tiny-dot"></i>
        城市微展览，让日常重新被看见
      </span>
      <span>ART MEETS EVERYDAY LIFE</span>
    </div>
    <div class="hero-grid">
      <div class="hero-copy">
        <p class="eyebrow">A SMALL SPACE. A DIFFERENT VIEW.</p>
        <h1>
          一场小展览，
          <br />
          一些
          <span class="accent-text">新相遇。</span>
        </h1>
        <p class="hero-text">
          在书店的一面墙，咖啡馆的转角，
          <br />
          让值得被看见的作品，走进城市的日常。
        </p>
        <RouterLink class="btn" to="/#exhibitions">
          去看一场展览
          <span aria-hidden="true">↗</span>
        </RouterLink>
        <div class="hero-small">
          <span class="line"></span>
          <span>从作品出发，也照顾每件实物的归途。</span>
        </div>
      </div>
      <div class="hero-visual">
        <div class="hero-image-wrap">
          <ArtImage
            :path="featured?.coverUrl"
            :alt="featured ? `${featured.title}展览封面插画` : '城市主题插画'"
            eager
          />
          <div class="image-corner">
            一日
            <br />
            一展
          </div>
        </div>
        <div class="floating-caption">
          <span class="caption-index">01 / EXHIBITION</span>
          <h2>{{ featured?.title || '把日常，挂在墙上。' }}</h2>
          <p>
            {{
              featured
                ? `${featured.city} · ${featured.venueName}`
                : '在小小的空间里，发现新的视角。'
            }}
          </p>
          <RouterLink
            v-if="featured"
            :to="`/exhibitions/${featured.id}`"
            class="circle-link"
            :aria-label="`查看${featured.title}`"
          >
            ↗
          </RouterLink>
        </div>
        <span class="visual-side-note">ORIGINAL CITY ILLUSTRATIONS</span>
      </div>
    </div>
  </section>
  <section class="exhibitions-section shell" id="exhibitions">
    <div class="section-heading">
      <div>
        <p class="eyebrow">SPACES, STORIES & EXHIBITIONS</p>
        <h2>
          走进一场展览
          <span class="small-red-dot">.</span>
        </h2>
      </div>
      <span class="section-aside" v-if="!loading && !error">
        {{ total }} 场公开展览
        <br />
        每个空间，都有自己的故事
      </span>
    </div>
    <div class="catalogue-toolbar">
      <span class="catalogue-label">
        展览精选
        <small>EXHIBITIONS</small>
      </span>
      <form class="search-form" @submit.prevent="search">
        <label class="sr-only" for="exhibition-search">搜索展览主题</label>
        <input
          id="exhibition-search"
          v-model="keyword"
          placeholder="搜索你感兴趣的展览主题"
          maxlength="100"
        />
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
      empty-title="暂时没有找到这场相遇"
      empty-text="试着换个关键词，或稍后回来看看新展览。"
      @retry="load()"
    >
      <div class="exhibition-grid">
        <RouterLink
          v-for="(item, index) in records"
          :key="item.id"
          :to="`/exhibitions/${item.id}`"
          class="exhibition-card"
        >
          <div class="exhibition-image">
            <ArtImage
              :path="item.coverUrl"
              :alt="`${item.title}封面插画`"
              :variant="index % 2 ? 'window' : 'city'"
            />
            <span class="image-index">
              {{ String((page - 1) * 6 + index + 1).padStart(2, '0') }}
            </span>
            <span class="card-open" aria-hidden="true">↗</span>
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
            <span>查看展览 ↗</span>
          </div>
        </RouterLink>
      </div>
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
        <p class="eyebrow">BEHIND EVERY EXHIBITION</p>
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
