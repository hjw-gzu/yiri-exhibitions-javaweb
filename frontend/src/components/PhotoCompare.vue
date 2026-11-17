<script setup>
import { computed, ref, watch, onBeforeUnmount, nextTick } from 'vue';
import { auth, clearSession } from '../api';
const props = defineProps({ loan: { type: Object, required: true } });
const active = ref({ RECEIVE: 0, RETURN: 0 }),
  states = ref({}),
  attempt = ref(0),
  sides = ['RECEIVE', 'RETURN'];
const captions = { RECEIVE: '入场记录', RETURN: '归还记录' };
const lightbox = ref(null), enlarged = ref(null);
async function enlarge(pair) {
  enlarged.value = pair;
  await nextTick();
  lightbox.value?.showModal();
}
function closePhoto() { lightbox.value?.close(); enlarged.value = null; }
const conditions = { NORMAL: '正常', MAINTENANCE: '维护中', RETIRED: '退役' };
const pairs = computed(() =>
  sides.map((kind) => {
    const record = props.loan.handovers?.find((h) => h.kind === kind);
    const photos = record
      ? (props.loan.photos || []).filter(
          (f) => f.purpose === 'HANDOVER' && String(f.handoverId) === String(record.id)
        )
      : [];
    const index = Math.min(active.value[kind], Math.max(photos.length - 1, 0));
    return { kind, record, photos, index, file: photos[index] };
  })
);
const keys = computed(() => pairs.value.map((p) => p.file?.id || '').join('/'));
let controller;
let generation = 0;
let urls = [];
function dispose() {
  closePhoto();
  generation++;
  controller?.abort();
  urls.forEach(URL.revokeObjectURL);
  urls = [];
}
async function load() {
  dispose();
  const gen = generation;
  const current = new AbortController();
  controller = current;
  states.value = {};
  const timeout = setTimeout(() => current.abort(), 15000);
  await Promise.all(
    pairs.value.map(async (p) => {
      if (!p.file) return;
      const kind = p.kind;
      states.value[kind] = { pending: true };
      try {
        const base = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');
        const response = await fetch(
          base + '/api/files/' + encodeURIComponent(p.file.id) + '/content',
          {
            headers: { Authorization: 'Bearer ' + auth.token },
            cache: 'no-store',
            signal: current.signal,
          }
        );
        if (response.status === 401) {
          if (gen === generation) {
            clearSession();
            window.dispatchEvent(new Event('yiri:session-expired'));
          }
          throw Error('登录已过期');
        }
        if (!response.ok) throw Error('当前图片不可读取');
        const blob = await response.blob();
        if (gen !== generation) return;
        const url = URL.createObjectURL(blob);
        urls.push(url);
        states.value[kind] = { url };
      } catch (e) {
        if (gen === generation) states.value[kind] = { error: current.signal.aborted ? '图片读取超时，请重新加载。' : e.message };
      }
    })
  );
  clearTimeout(timeout);
}
watch([keys, attempt], load, { immediate: true });
onBeforeUnmount(dispose);
</script>
<template>
  <section class="photo-comparison">
    <div class="section-rule">
      <h2>交接照片对照</h2>
      <span>{{ loan.exhibitCode }}</span>
    </div>
    <div class="comparison-pair">
      <article v-for="p in pairs" :key="p.kind">
        <header>
          <strong>{{ captions[p.kind] }}</strong>
          <span>{{ p.record ? conditions[p.record.conditionStatus] : '待交接' }}</span>
        </header>
        <div class="capture-frame">
          <button class="photo-open" type="button"
            v-if="states[p.kind]?.url && p.file"
            :aria-label="'放大' + captions[p.kind] + ' · ' + loan.exhibitCode"
            @click="enlarge(p)">
            <img :src="states[p.kind].url" :alt="loan.artworkTitle + ' · ' + loan.exhibitCode + ' · ' + captions[p.kind]" />
            <span aria-hidden="true">放大查看</span>
          </button>
          <span v-else-if="states[p.kind]?.pending">正在读取图片…</span>
          <span v-else-if="states[p.kind]?.error" role="alert">
            {{ states[p.kind].error }}
            <button @click="attempt++">重试</button>
          </span>
          <span v-else>
            {{
              p.record ? '本次交接未附照片' : p.kind === 'RETURN' ? '尚未登记归还' : '尚未办理入场'
            }}
          </span>
        </div>
        <nav v-if="p.photos.length > 1" :aria-label="captions[p.kind] + '照片选择'">
          <button
            v-for="(f, index) in p.photos"
            :key="f.id"
            :aria-pressed="p.index === index"
            @click="active[p.kind] = index"
          >
            图 {{ index + 1 }}
          </button>
        </nav>
        <small v-if="p.record">{{ p.record.happenedAt.replace('T', ' ') }}</small>
        <p v-if="p.record">{{ p.record.note }}</p>
        <small v-if="p.kind === 'RETURN' && p.record">
          {{ p.record.confirmedBy ? '物主已确认收件' : '等待物主确认' }}
        </small>
      </article>
    </div>
    <dialog ref="lightbox" class="photo-lightbox" aria-labelledby="photo-dialog-title" @click="$event.target === lightbox && closePhoto()" @cancel="closePhoto">
      <template v-if="enlarged">
        <header>
          <h3 id="photo-dialog-title">{{ loan.exhibitCode }} · {{ captions[enlarged.kind] }}</h3>
          <button type="button" autofocus @click="closePhoto">关闭照片</button>
        </header>
        <img :src="states[enlarged.kind]?.url" :alt="loan.artworkTitle + ' · ' + captions[enlarged.kind]" />
        <p>{{ enlarged.record?.note }}</p>
      </template>
    </dialog>
  </section>
</template>
