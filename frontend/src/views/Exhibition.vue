<script setup>
import { nextTick, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import { request, statuses, dateRange, auth } from '../api';
import ArtImage from '../components/ArtImage.vue';
import AsyncState from '../components/AsyncState.vue';
import ArtworkFigure from '../components/ArtworkFigure.vue';
import IllustratedAction from '../components/IllustratedAction.vue';
import { takePublicExhibition } from '../publicExhibitionTransfer';
const route = useRoute();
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
        <div class="detail-title">
          <div>
            <h1 tabindex="-1">{{ exhibition.title }}</h1>
          </div>
          <span class="status" :data-status="exhibition.status">
            {{ statuses[exhibition.status] || exhibition.status }}
          </span>
        </div>
        <div class="detail-cover">
          <ArtImage :path="exhibition.coverUrl" :alt="`${exhibition.title}展览封面`" eager />
          <div class="detail-cover-label">
            <span>{{ exhibition.city }}</span>
            <span>{{ exhibition.venueName }}</span>
          </div>
        </div>
        <dl class="detail-meta">
          <div>
            <dt>展出时间 / WHEN</dt>
            <dd>{{ dateRange(exhibition.openingDate, exhibition.closingDate) }}</dd>
          </div>
          <div>
            <dt>展览空间 / WHERE</dt>
            <dd>
              {{ exhibition.venueName }}
              <small>{{ exhibition.address }}</small>
            </dd>
          </div>
          <div>
            <dt>参展作品 / WORKS</dt>
            <dd>
              {{ exhibition.artworkCount }} 件
              <small>作品图片均经公开授权</small>
            </dd>
          </div>
        </dl>
        <div class="curatorial-note">
          <h2>关于这场展览</h2>
          <div>
            <h2>停下来，看一看。</h2>
            <p>{{ exhibition.introduction || '策展介绍正在整理中。' }}</p>
          </div>
        </div>
        <div class="section-heading">
          <div>
            <h2>
              在这里，被看见
              <span class="small-red-dot">.</span>
            </h2>
          </div>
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
              class="work-card"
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
                <span class="work-number">{{ String(index + 1).padStart(2, '0') }}</span>
              </div>
              <p class="work-dimensions">{{ work.widthMm }} × {{ work.heightMm }} mm · 登记展件尺寸</p>
              <p v-if="work.sourceCredit" class="source-credit">{{ work.sourceCredit }}</p>
              <a v-if="work.sourceUrl?.startsWith('https://')" class="source-link" :href="work.sourceUrl" target="_blank" rel="noopener noreferrer">馆藏来源 ↗</a>
            </article>
          </div>
        </AsyncState>
        <div class="detail-closing">
          <div>
            <h2>下一个故事，也许来自你。</h2>
          </div>
          <IllustratedAction
            v-if="exhibition.status === 'COLLECTING' && (!auth.user || auth.user.role === 'PROVIDER')"
            :to="{ path: '/studio', query: { show: exhibition.id } }"
            image="/art/city-scenes/window.jpg" label="申请参加本展 ↗" description="选择你的作品与实物，提交借展申请"
          />
          <IllustratedAction v-else :to="auth.user ? '/workspace' : '/register'"
            :label="auth.user ? '前往我的工作台 ↗' : '成为作品提供者 ↗'" description="把下一场相遇，安排在这里" />
        </div>
      </template>
    </AsyncState>
  </div>
</template>
