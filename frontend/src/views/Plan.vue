<script setup>
import { computed, onMounted, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute, onBeforeRouteLeave, onBeforeRouteUpdate } from 'vue-router';
import { auth, statuses, dateRange } from '../api';
import { change, read } from '../studio';
import {
  fixed,
  normalizeItems,
  sameItems,
  placementIssue,
  replaceAssignment,
  differences,
} from '../planner';
const route = useRoute();
const recovery = ref([]);
const show = ref(null),
  plan = ref(null),
  slots = ref([]),
  draft = ref([]),
  undo = ref([]),
  selection = ref(''),
  focusedSlot = ref(''),
  busy = ref(false),
  error = ref(''),
  feedback = ref(''),
  remote = ref(null),
  tab = ref('map');
const dirty = computed(() => !!plan.value && !sameItems(draft.value, plan.value.items));
const editable = computed(
  () => auth.user?.role === 'CURATOR' && show.value?.status === 'COLLECTING'
);
const objects = computed(() => plan.value?.objects || []);
const selected = computed(() => objects.value.find((x) => String(x.loanId) === selection.value));
const current = computed(() => draft.value.find((x) => x.loanId === selection.value));
const details = computed(() => slots.value.find((x) => String(x.slot.id) === focusedSlot.value));
const options = computed(() =>
  objects.value.filter((o) => !fixed(o) || draft.value.some((i) => i.loanId === String(o.loanId)))
);
const slotName = (id) =>
  slots.value.find((s) => String(s.slot.id) === String(id))?.slot.code || '未分配';
const title = (id) => objects.value.find((o) => String(o.loanId) === String(id))?.title || '实物';
const method = (m) => (m === 'WALL' ? '墙面' : '画架');
const fitDrawing = computed(() => {
  if (!selected.value || !details.value) return null;
  const o = selected.value,
    s = details.value.slot;
  const scale = Math.min(
    210 / Math.max(o.widthMm, s.maxWidthMm),
    113 / Math.max(o.heightMm, s.maxHeightMm)
  );
  const bounds = (w, h) => ({
    x: 120 - (w * scale) / 2,
    y: 64 - (h * scale) / 2,
    width: w * scale,
    height: h * scale,
  });
  return {
    slot: bounds(s.maxWidthMm, s.maxHeightMm),
    object: bounds(o.widthMm, o.heightMm),
    fits:
      o.widthMm <= s.maxWidthMm &&
      o.heightMm <= s.maxHeightMm &&
      o.displayMethod === s.displayMethod,
  };
});
const assigned = (option) => draft.value.find((a) => a.slotId === String(option.slot.id));
const markerType = (o) => {
  const a = assigned(o);
  return a
    ? fixed(objects.value.find((x) => String(x.loanId) === a.loanId))
      ? 'fixed'
      : 'assigned'
    : !o.available
      ? 'blocked'
      : 'free';
};
let generation = 0;
async function fetchSnapshot(id) {
  const exhibition = await read('/exhibitions/' + id);
  const [layout, positions] = await Promise.all([
    read('/exhibitions/' + id + '/layout'),
    read(
      '/venues/' +
        exhibition.venueId +
        '/slots?' +
        new URLSearchParams({
          fromDate: exhibition.entryDate,
          toDate: exhibition.returnDueDate,
          exhibitionId: id,
        })
    ),
  ]);
  return { exhibition, layout, positions };
}
function useSnapshot(snapshot) {
  show.value = snapshot.exhibition;
  plan.value = snapshot.layout;
  slots.value = snapshot.positions;
  draft.value = normalizeItems(plan.value.items);
  undo.value = [];
  remote.value = null;
  const chosen = String(route.query.loan || selection.value || '');
  selection.value = objects.value.some((o) => String(o.loanId) === chosen) ? chosen : '';
  focusedSlot.value = current.value?.slotId || '';
}
async function load() {
  recovery.value = [];
  const seq = ++generation;
  busy.value = true;
  error.value = '';
  plan.value = null;
  show.value = null;
  draft.value = [];
  feedback.value = '';
  try {
    const snap = await fetchSnapshot(route.params.id);
    if (seq === generation) useSnapshot(snap);
  } catch (e) {
    if (seq === generation) error.value = e.message;
  } finally {
    if (seq === generation) busy.value = false;
  }
}
watch(() => route.params.id, load, { immediate: true });
function choose(o) {
  selection.value = String(o.loanId);
  focusedSlot.value = current.value?.slotId || '';
  error.value = '';
  feedback.value = '';
}
let labelEditStarted = false;
function edit(next, remember = true) {
  if (sameItems(next, draft.value)) return;
  if (remember) undo.value.push(normalizeItems(draft.value));
  draft.value = normalizeItems(next);
  error.value = '';
  feedback.value = '草案已修改';
}
function position(o, object = selected.value) {
  focusedSlot.value = String(o.slot.id);
  error.value = '';
  if (!editable.value || !object || busy.value || remote.value) return;
  const issue = placementIssue(object, o, draft.value);
  if (issue) {
    error.value = issue;
    return;
  }
  edit(replaceAssignment(draft.value, object, o.slot.id));
}
function drop(event, o) {
  const id = event.dataTransfer?.getData('text/plain');
  const object = objects.value.find((x) => String(x.loanId) === id);
  if (object) {
    choose(object);
    position(o, object);
  }
}
function remove() {
  if (current.value && editable.value && !fixed(selected.value))
    edit(draft.value.filter((i) => i !== current.value));
}
function label(event) {
  if (!current.value || fixed(selected.value) || !editable.value) return;
  const text = event.target.value;
  if (current.value.labelText === text) return;
  edit(draft.value.map((i) => i === current.value ? { ...i, labelText: text } : i), !labelEditStarted);
  labelEditStarted = true;
}
async function save() {
  if (busy.value || !dirty.value || !editable.value || remote.value || recovery.value.length) return;
  busy.value = true;
  error.value = '';
  let committed = false;
  try {
    const result = await change(
      '/exhibitions/' + show.value.id + '/layout',
      { expectedLayoutVersion: plan.value.layoutVersion, items: normalizeItems(draft.value) },
      'PUT'
    );
    committed = true;
    plan.value = result;
    draft.value = normalizeItems(result.items);
    undo.value = [];
    useSnapshot(await fetchSnapshot(show.value.id));
    feedback.value = '方案已保存 · 版本 ' + plan.value.layoutVersion;
  } catch (e) {
    error.value = committed ? '方案已保存，重新读取失败。请刷新查看。' : e.message;
    if (!committed && (e.status === 409 || e.code === 'VERSION_CONFLICT')) {
      try {
        remote.value = await fetchSnapshot(show.value.id);
      } catch {
        error.value += ' 最新方案读取失败。';
      }
    }
  } finally {
    busy.value = false;
  }
}
function undoOnce() {
  if (undo.value.length) {
    draft.value = undo.value.pop();
    feedback.value = '已撤销一步';
    error.value = '';
  }
}
function abandon() {
  draft.value = normalizeItems(plan.value.items);
  undo.value = [];
  error.value = '';
  feedback.value = '已还原保存版本';
}
function downloadDraft() {
  const file = new Blob([JSON.stringify({ exhibitionId: show.value.id, title: show.value.title,
    savedAt: new Date().toISOString(), basedOnVersion: plan.value.layoutVersion,
    items: normalizeItems(draft.value) }, null, 2)], { type: 'application/json;charset=utf-8' });
  const url = URL.createObjectURL(file), link = document.createElement('a');
  link.href = url; link.download = '布展草稿-' + show.value.id + '-v' + plan.value.layoutVersion + '.json';
  link.click(); setTimeout(() => URL.revokeObjectURL(url), 1000);
  feedback.value = '草稿副本已导出，请保存下载文件。';
}
function beginRecovery() {
  const changes = differences(plan.value.items, draft.value);
  useSnapshot(remote.value);
  recovery.value = changes;
  error.value = '';
  feedback.value = '已载入最新方案，请逐项决定是否重用草稿修改。';
}
function reapply(item) {
  const object = objects.value.find(o => String(o.loanId) === item.loanId);
  if (!object || fixed(object)) { error.value = '这件实物已锁定或不再参与本展，无法重用此修改。'; return; }
  const next = item.after;
  if (next) {
    const slot = slots.value.find(o => String(o.slot.id) === next.slotId);
    const issue = slot ? placementIssue(object, slot, draft.value) : '原展位已不存在。';
    if (issue) { error.value = issue + ' 可保留服务器内容，再手动安排。'; return; }
  }
  edit([...draft.value.filter(i => i.loanId !== item.loanId), ...(next ? [next] : [])]);
  recovery.value = recovery.value.filter(x => x !== item);
}
function canLeave() {
  return !busy.value && ((!dirty.value && !recovery.value.length) || window.confirm('草案尚未保存，确定离开吗？'));
}
onBeforeRouteLeave(canLeave);
onBeforeRouteUpdate(canLeave);
function beforeUnload(e) {
  if (dirty.value || recovery.value.length) {
    e.preventDefault();
    e.returnValue = '';
  }
}
onMounted(() => window.addEventListener('beforeunload', beforeUnload));
function onAssistantApplied(event) {
  if (String(event.detail) !== String(route.params.id)) return;
  if (dirty.value || recovery.value.length) {
    feedback.value = '助理已更新服务器上的文案。你的本地布展调整仍保留，保存时请核对版本差异。';
  } else load();
}
onMounted(() => window.addEventListener('yiri:assistant-applied', onAssistantApplied));
onBeforeUnmount(() => {
  window.removeEventListener('yiri:assistant-applied', onAssistantApplied);
  generation++;
  window.removeEventListener('beforeunload', beforeUnload);
});
</script>
<template>
  <main class="plan-page shell">
    <RouterLink class="back-link" :to="{ path: '/studio', query: { show: route.params.id } }">
      ← 展览执行 / 布展工作台
    </RouterLink>
    <header class="plan-title">
      <div>

        <h1>{{ show?.title || '场地布展图' }}</h1>
      </div>
      <div v-if="show" class="plan-period">
        <span class="status" :data-status="show.status">{{ statuses[show.status] }}</span>
        <span>{{ dateRange(show.entryDate, show.returnDueDate) }}</span>
      </div>
    </header>
    <p v-if="!plan && busy" role="status">正在读取场地和方案…</p>
    <p v-if="error && !plan" role="alert">
      {{ error }}
      <button @click="load">重新读取</button>
    </p>
    <template v-if="plan">
      <div class="plan-body">
        <section class="plan-board">
          <header class="board-bar">
            <div>
              <h2>{{ plan.venue.name }}</h2>
              <small>
                {{ plan.venue.planWidthMm / 1000 }} × {{ plan.venue.planHeightMm / 1000 }} m
              </small>
            </div>
            <nav aria-label="展位视图">
              <button :aria-pressed="tab === 'map'" @click="tab = 'map'">平面图</button>
              <button :aria-pressed="tab === 'list'" @click="tab = 'list'">展位清单</button>
            </nav>
          </header>
          <div v-if="tab === 'map'" class="drawing">
            <div
              class="drawing-room"
              :style="{ '--room-ratio': plan.venue.planWidthMm + '/' + plan.venue.planHeightMm }"
            >
              <div class="drawing-inset">
                <button
                  v-for="o in slots"
                  :key="o.slot.id"
                  class="map-mark"
                  :class="[markerType(o), { focused: focusedSlot === String(o.slot.id) }]"
                  :style="{
                    left: (100 * o.slot.xMm) / plan.venue.planWidthMm + '%',
                    top: (100 * o.slot.yMm) / plan.venue.planHeightMm + '%',
                  }"
                  :aria-label="o.slot.code + ' ' + o.slot.name"
                  :title="o.slot.name"
                  @click="position(o)"
                  @dragover.prevent
                  @drop.prevent="drop($event, o)"
                >
                  {{ o.slot.code }}
                  <small v-if="assigned(o)" class="pin-caption">
                    {{ title(assigned(o).loanId) }}
                  </small>
                </button>
              </div>
            </div>
            <div class="map-key">
              <span class="free">空闲</span>
              <span class="assigned">已分配</span>
              <span class="fixed">锁定</span>
              <span class="blocked">不可用</span>
            </div>
          </div>
          <div v-else class="slot-directory">
            <button v-for="o in slots" :key="o.slot.id" @click="position(o)">
              <strong>{{ o.slot.code }} · {{ o.slot.name }}</strong>
              <span>
                {{ assigned(o) ? title(assigned(o).loanId) : o.available ? '空闲' : '不可用' }}
              </span>
            </button>
          </div>
          <p v-if="!slots.length" class="panel-hint">此场地还没有固定展位。</p>
          <div class="slot-description" v-if="details">
            <strong>{{ details.slot.code }} · {{ details.slot.name }}</strong>
            <span>
              {{ method(details.slot.displayMethod) }} · 上限 {{ details.slot.maxWidthMm }} ×
              {{ details.slot.maxHeightMm }} mm
            </span>
          </div>
          <div class="fit-check" v-if="fitDrawing">
            <svg
              viewBox="0 0 240 128"
              role="img"
              :aria-label="selected.title + '与' + details.slot.code + '尺寸对照'"
            >
              <rect v-bind="fitDrawing.slot" class="slot-limit" />
              <rect
                v-bind="fitDrawing.object"
                :class="fitDrawing.fits ? 'piece-fit' : 'piece-over'"
              />
            </svg>
            <div>
              <strong>尺寸校对 · {{ fitDrawing.fits ? '可容纳' : '规格不符' }}</strong>
              <small>
                {{ selected.title }} · {{ selected.widthMm }} × {{ selected.heightMm }} mm
              </small>
              <small>
                {{ details.slot.code }} · {{ details.slot.maxWidthMm }} ×
                {{ details.slot.maxHeightMm }} mm
              </small>
            </div>
          </div>
          <div class="plan-counters">
            <span>
              <b>{{ slots.length }}</b>
              个展位
            </span>
            <span>
              <b>{{ draft.length }}</b>
              件已安排
            </span>
            <span>
              <b>{{ plan.layoutVersion }}</b>
              方案版本
            </span>
          </div>
        </section>
        <aside class="object-index">
          <h2>参展实物</h2>
          <p class="panel-hint">
            {{ editable ? '选中实物，再点击展位；也可拖放。' : '选择实物查看已保存的位置。' }}
          </p>
          <p v-if="!options.length">暂无可安排实物。</p>
          <button
            v-for="o in options"
            :key="o.loanId"
            class="object-ticket"
            :aria-pressed="selection === String(o.loanId)"
            :draggable="editable && !fixed(o) && !remote && !busy"
            @dragstart="
              $event.dataTransfer.setData('text/plain', String(o.loanId));
            "
            @click="choose(o)"
          >
            <strong>{{ o.title }}</strong>
            <small>{{ o.code }} · {{ o.widthMm }} × {{ o.heightMm }} mm</small>
            <span>
              {{ slotName(draft.find((a) => a.loanId === String(o.loanId))?.slotId) }} ·
              {{ statuses[o.status] }}
            </span>
          </button>
        </aside>
      </div>
      <section v-if="selected" class="label-editor">
        <div>
          <strong>{{ selected.title }}</strong>
          <small>
            {{ method(selected.displayMethod) }} · {{ selected.widthMm }} ×
            {{ selected.heightMm }} mm
          </small>
        </div>
        <label v-if="current">
          展签
          <input
            :value="current.labelText"
            :disabled="busy || !editable || fixed(selected) || !!remote"
            maxlength="1000"
            @focus="labelEditStarted = false"
              @input="label"
          />
        </label>
        <button
          v-if="current && editable && !fixed(selected)"
          :disabled="busy || !!remote"
          @click="remove"
        >
          移出展位
        </button>
        <span v-if="fixed(selected)">当前位置锁定</span>
      </section>
      <details v-if="plan.history?.length" class="allocation-history">
        <summary>历史分配 · {{ plan.history.length }} 条</summary>
        <ol>
          <li v-for="h in plan.history" :key="h.id">
            <strong>{{ h.slotCode }} · {{ h.title }}</strong>
            <span>{{ h.labelText }}</span>
            <small>
              版本 {{ h.planVersion }} · {{ h.releasedAt.replace('T', ' ') }} ·
              {{ h.releaseReason }}
            </small>
          </li>
        </ol>
      </details>
      <p v-if="error" class="action-error" role="alert">{{ error }}</p>
      <section v-if="remote" class="version-compare">
        <h3>草案与服务器方案</h3>
        <p>当前保存版本 {{ remote.layout.layoutVersion }}。以下列出分配或展签有差异的实物。</p>
        <p v-for="d in differences(draft, remote.layout.items)" :key="d.loanId">
          {{ title(d.loanId) }}：草案 {{ slotName(d.before?.slotId) }}「{{
            d.before?.labelText || '—'
          }}」 / 服务器 {{ slotName(d.after?.slotId) }}「{{ d.after?.labelText || '—' }}」
        </p>
        <div class="recovery-actions">
        <button @click="downloadDraft">下载草稿副本</button>
        <button @click="beginRecovery">载入最新方案并逐项重用修改</button>
        <button
          @click="
            useSnapshot(remote);
            error = '';
            feedback = '已读取最新方案';
          "
        >
          放弃本地草案，载入服务器版本
        </button>
        </div>
      </section>
      <section v-if="recovery.length" class="version-compare">
        <h3>重用草稿修改 · 剩余 {{ recovery.length }} 项</h3>
        <p>每项修改都会重新检查尺寸、展位占用和实物状态。完成选择后再保存。</p>
        <ul class="recovery-list">
          <li v-for="item in recovery" :key="item.loanId">
            <div><strong>{{ title(item.loanId) }}</strong><small>草稿：{{ item.after ? slotName(item.after.slotId) + ' · ' + item.after.labelText : '移出展位' }}</small></div>
            <div class="recovery-actions">
              <button @click="reapply(item)">重用此项</button>
              <button @click="recovery = recovery.filter(x => x !== item)">保留服务器内容</button>
            </div>
          </li>
        </ul>
      </section>
      <footer class="plan-tools">
        <span role="status">
          {{ feedback || (editable ? '筹备期可编辑' : '只读方案') }}{{ dirty ? ' · 尚未保存' : '' }}
        </span>
        <template v-if="editable">
          <button :disabled="busy || !undo.length || !!remote" @click="undoOnce">撤销一步</button>
          <button :disabled="busy || !dirty || !!remote" @click="abandon">还原</button>
          <button class="btn small" :disabled="busy || !dirty || !!remote || !!recovery.length" @click="save">
            保存方案
          </button>
        </template>
      </footer>
    </template>
  </main>
</template>
