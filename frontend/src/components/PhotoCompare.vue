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
const closedWithoutHandover = computed(() => ['CANCELLED', 'REJECTED'].includes(props.loan.status));
function missingRecord(kind) {
  if (closedWithoutHandover.value || props.loan.status === 'RETURNED') return '无交接记录';
  return kind === 'RETURN' ? '尚未登记归还' : '尚未办理入场';
}
function formatTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 19) : '';
}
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
const hasRecord = computed(() => pairs.value.some((p) => p.record));
const hasPhotos = computed(() => pairs.value.some((p) => p.photos.length));
const loadingPhoto = computed(() => Object.values(states.value).some((state) => state.pending));
const conditionReading = computed(() => {
  const [arrival, departure] = pairs.value.map((p) => p.record);
  if (!arrival && !departure) {
    if (closedWithoutHandover.value) return '本单已结束，未发生实物交接。';
    if (props.loan.status === 'RETURNED') return '本单已归还，档案中缺少两次交接登记。';
    return '接收实物后，这里会显示入场时登记的物况。';
  }
  if (!arrival) return '缺少入场记录，无法核对两次登记的物况。';
  if (!departure) {
    return props.loan.status === 'RETURNED'
      ? '本单已归还，档案中缺少归还交接登记。'
      : '入场记录已留档，归还登记后可对照两次物况。';
  }
  const received = conditions[arrival.conditionStatus];
  const returned = conditions[departure.conditionStatus];
  if (!received || !returned) return '物况登记不完整，请核对两次交接说明。';
  if (arrival.conditionStatus === departure.conditionStatus) return `两次登记的物况一致（${received}）。`;
  return `入场登记为「${received}」，归还登记为「${returned}」。`;
});
const needsReview = computed(() => {
  const [arrival, departure] = pairs.value.map((p) => p.record);
  return arrival && departure && arrival.conditionStatus !== departure.conditionStatus;
});
function printSheet() {
  window.print();
}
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
  <section class="photo-comparison" aria-label="交接核对">
    <header class="handover-print-title">
      <p>一日策展 · {{ loan.exhibitionTitle }}</p>
      <h1>交接核对单</h1>
      <p>{{ loan.artworkTitle }} · 实物 {{ loan.exhibitCode }} · 借展单 {{ loan.orderNo }}</p>
    </header>
    <div class="section-rule handover-toolbar">
      <h2>交接照片对照</h2>
      <button v-if="hasRecord" class="handover-print-action" type="button" aria-label="打印交接核对单" :disabled="loadingPhoto" @click="printSheet">
        打印核对单
      </button>
    </div>
    <p class="condition-reading" :class="{ 'condition-changed': needsReview }">{{ conditionReading }}</p>
    <div class="comparison-pair" :class="{ 'text-records': !hasPhotos }">
      <article v-for="p in pairs" :key="p.kind">
        <header>
          <strong>{{ captions[p.kind] }}</strong>
          <span>{{ p.record ? conditions[p.record.conditionStatus] || '物况未登记' : missingRecord(p.kind) }}</span>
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
              p.record ? '本次交接未附照片' : '无交接照片'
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
        <template v-if="p.record">
          <p v-if="p.file" class="photo-source">图 {{ p.index + 1 }}/{{ p.photos.length }} · {{ p.file.originalName }}</p>
          <dl class="handover-meta">
            <div><dt>记录编号</dt><dd>#{{ p.record.id }}</dd></div>
            <div v-if="p.record.happenedAt"><dt>登记时间</dt><dd>{{ formatTime(p.record.happenedAt) }}</dd></div>
            <div v-if="p.record.fromName"><dt>交出人</dt><dd>{{ p.record.fromName }}</dd></div>
            <div v-if="p.record.toName"><dt>接收人</dt><dd>{{ p.record.toName }}</dd></div>
            <div v-if="p.record.recordedByName"><dt>登记人</dt><dd>{{ p.record.recordedByName }}</dd></div>
          </dl>
          <p v-if="p.record.note" class="handover-note">{{ p.record.note }}</p>
          <p v-if="p.kind === 'RETURN'" class="handover-confirmation">
            <span>{{ p.record.confirmedBy ? '物主已确认收件' : '等待物主确认' }}</span>
            <template v-if="p.record.confirmedBy"> · {{ p.record.confirmedByName || '#' + p.record.confirmedBy }}
              <time v-if="p.record.confirmedAt" :datetime="p.record.confirmedAt">{{ formatTime(p.record.confirmedAt) }}</time>
            </template>
          </p>
        </template>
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

<style scoped>
.photo-comparison .handover-toolbar { align-items: center; gap: .75rem; }
.handover-toolbar h2 { margin-block: 0; }
.handover-print-action { min-height: 44px; margin-inline-start: auto; }
.condition-reading { margin: .8rem 0 1rem; color: var(--green); }
.condition-changed { color: var(--accent); font-weight: 600; }
.comparison-pair article { min-width: 0; }
.comparison-pair.text-records .capture-frame { aspect-ratio: auto; min-height: 3rem; }
.comparison-pair .photo-source { margin: .5rem 0; font-size: var(--text-meta); color: var(--muted); }
.handover-meta { margin: 1rem 0 .55rem; font-size: var(--text-meta); font-variant-numeric: tabular-nums; }
.handover-meta div { display: grid; grid-template-columns: 4.5em minmax(0, 1fr); gap: .4em; margin-block: .18rem; }
.handover-meta dt { color: var(--muted); }
.handover-meta dd { margin: 0; overflow-wrap: anywhere; }
.handover-note { white-space: pre-wrap; }
.handover-confirmation { padding-block-start: .6rem; border-block-start: 1px solid var(--line); }
.handover-confirmation time { display: block; font-variant-numeric: tabular-nums; }
.handover-print-title { display: none; }
</style>

<style>
/* The printed dossier uses the same authorized records and selected photos as the screen. */
@media print {
  @page handover { size: A4; margin: 16mm; }
  body:has(.loan-page .photo-comparison) { page: handover; background: white; min-width: 0; }
  #app:has(.loan-page .photo-comparison) > :not(main),
  main:has(.loan-page .photo-comparison) > :not(.loan-page),
  .loan-page:has(.photo-comparison) > :not(.loan-record-grid),
  .loan-record-grid:has(.photo-comparison) > :not(.loan-primary),
  .loan-primary:has(.photo-comparison) > :not(.photo-comparison),
  .photo-comparison .handover-toolbar, .photo-comparison .comparison-pair nav,
  .photo-comparison .photo-open span, .photo-comparison button:not(.photo-open),
  .photo-comparison dialog { display: none !important; }
  .loan-page:has(.photo-comparison), .loan-record-grid:has(.photo-comparison),
  .loan-primary:has(.photo-comparison), .loan-page .photo-comparison {
    display: block; max-width: none; width: 100%; padding: 0; margin: 0;
  }
  .photo-comparison .handover-print-title { display: block; border-block-end: 1pt solid; }
  .handover-print-title h1 { font: bold 23pt var(--serif); }
  .photo-comparison .comparison-pair { display: block; }
  .photo-comparison .comparison-pair article {
    display: flow-root; margin: 4mm 0; padding: 3mm; background: white;
  }
  .photo-comparison .comparison-pair article header { display: flex; margin-bottom: 3mm; }
  .photo-comparison .capture-frame { width: 48mm; height: 36mm; float: right; margin: 0 0 3mm 3mm; }
  .photo-comparison .capture-frame:not(:has(img)) { height: auto; }
  .photo-comparison .handover-note, .photo-comparison .handover-confirmation { clear: both; }
}
</style>
