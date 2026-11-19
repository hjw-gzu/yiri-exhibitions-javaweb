<script setup>
import { ref, computed, onMounted, watch, onBeforeUnmount } from 'vue';
import { auth } from '../api';
import { change, read, upload, useOperation } from '../studio';
const props = defineProps({ loan: { type: Object, required: true } });
const emit = defineEmits(['updated']);
const op = ref(''),
  note = ref(''),
  condition = ref('NORMAL'),
  resolution = ref('RETURN'),
  kind = ref('DAMAGE'),
  image = ref(null),
  target = ref('');
const eventPage = ref(1),
  timeline = ref(null),
  staff = ref([]),
  show = ref(null),
  photoURL = ref(''),
  photoName = ref('');
const { busy, error, message, execute } = useOperation();
const translations = {
  SUBMIT: '提出借展',
  APPROVE: '批准',
  REJECT: '拒绝',
  CANCEL: '取消',
  RECEIVE: '入场接收',
  INSTALL: '确认安装',
  REMOVE: '实际撤下',
  WITHDRAW: '提前退展',
  RETURN_PREPARE: '登记归还交接',
  RETURN_CONFIRM: '物主确认归还',
  REPORT: '报告异常',
  ASSIGN: '认领处理',
  NOTE: '补充记录',
  SUBMIT_REVIEW: '提交复核',
  REVIEW_ACCEPT: '认可处置',
  REVIEW_REJECT: '退回处理',
  CUSTODY_TRANSFER: '移交保管',
  OPEN: '已登记异常',
  PROCESSING: '处理中',
  WAITING_REVIEW: '等待物主复核',
  CLOSED: '已结案',
};
const incident = computed(() => props.loan.incidents?.find((i) => i.status !== 'CLOSED'));
const pending = computed(() =>
  props.loan.handovers?.find((h) => h.kind === 'RETURN' && !h.confirmedBy)
);
const returnReady = computed(() =>
  props.loan.status === 'RETURN_PENDING' && !props.loan.isInstalled && !incident.value
);
const returnNeedsUpdate = computed(() =>
  pending.value && pending.value.conditionStatus !== props.loan.conditionStatus
);
const conditionLabels = { NORMAL: '正常', MAINTENANCE: '维护中', RETIRED: '退役' };
const role = auth.user.role,
  crew = ['CURATOR', 'STAFF'].includes(role),
  provider = role === 'PROVIDER',
  curator = role === 'CURATOR';
const actions = computed(() => {
  const s = props.loan.status,
    a = [],
    phase = show.value?.status;
  if (s === 'SUBMITTED' && curator) a.push('APPROVE', 'REJECT');
  if ((s === 'SUBMITTED' && provider) || (s === 'APPROVED' && (provider || curator)))
    a.push('CANCEL');
  if (s === 'APPROVED' && crew && phase === 'COLLECTING') a.push('RECEIVE');
  if (s === 'RECEIVED' && crew && phase === 'COLLECTING') a.push('INSTALL');
  if (
    props.loan.isInstalled &&
    crew &&
    (['EXCEPTION', 'RETURN_PENDING'].includes(s) || (s === 'INSTALLED' && phase === 'COLLECTING'))
  )
    a.push('REMOVE');
  if (curator && ['COLLECTING', 'READY'].includes(phase) && ['RECEIVED', 'INSTALLED'].includes(s))
    a.push('WITHDRAW');
  if (returnReady.value && crew && (!pending.value || returnNeedsUpdate.value))
    a.push('RETURN_PREPARE');
  if (returnReady.value && provider && pending.value && !returnNeedsUpdate.value)
    a.push('RETURN_CONFIRM');
  if (crew && ['RECEIVED', 'INSTALLED', 'ON_DISPLAY', 'RETURN_PENDING'].includes(s))
    a.push('REPORT');
  if (
    crew &&
    ['EXCEPTION', 'RECEIVED', 'INSTALLED', 'ON_DISPLAY', 'RETURN_PENDING'].includes(s) &&
    !pending.value
  )
    a.push('CUSTODY_TRANSFER');
  if (incident.value && role !== 'ADMIN') {
    a.push('NOTE');
    if (crew && ['OPEN', 'PROCESSING'].includes(incident.value.status)) a.push('ASSIGN');
    if (
      crew &&
      incident.value.status === 'PROCESSING' &&
      (curator || String(incident.value.assignedTo) === String(auth.user.id))
    )
      a.push('SUBMIT_REVIEW');
    if (provider && incident.value.status === 'WAITING_REVIEW')
      a.push('REVIEW_ACCEPT', 'REVIEW_REJECT');
  }
  return a;
});
const displayAction = {
  ...translations,
  APPROVE: '批准借展',
  REJECT: '拒绝借展',
  REMOVE: '确认已撤下',
};
async function load() {
  show.value = await read('/exhibitions/' + props.loan.exhibitionId);
  timeline.value = await read(
    '/loans/' + props.loan.id + '/timeline?page=' + eventPage.value + '&pageSize=8'
  );
  staff.value = crew ? show.value.staffMembers || [] : [];
}
onMounted(() => execute(load));
watch(
  () => props.loan.id,
  () => {
    eventPage.value = 1;
    op.value = '';
    execute(load);
  }
);
watch(op, () => {
  condition.value = 'NORMAL';
  target.value = '';
  image.value = null;
  note.value = '';
});
function submit() {
  execute(async () => {
    const l = props.loan,
      base = '/loans/' + l.id + '/',
      v = l.version,
      why = note.value;
    let files = [];
    const purposes = {
      RECEIVE: 'HANDOVER',
      RETURN_PREPARE: 'HANDOVER',
      REPORT: 'INCIDENT',
      NOTE: 'INCIDENT',
    };
    if (image.value && purposes[op.value]) files = [await upload(image.value, purposes[op.value])];
    const body = { expectedVersion: v, reason: why };
    const commands = {
      APPROVE: ['decisions', { ...body, decision: 'APPROVE' }],
      REJECT: ['decisions', { ...body, decision: 'REJECT' }],
      CANCEL: ['cancellations', body],
      RECEIVE: [
        'receipts',
        { expectedVersion: v, conditionStatus: 'NORMAL', conditionNote: why, attachmentIds: files },
      ],
      INSTALL: ['installations', body],
      REMOVE: ['removals', { ...body, mode: l.status === 'INSTALLED' ? 'REPOSITION' : 'TEARDOWN' }],
      WITHDRAW: ['withdrawals', { ...body, removalNote: l.isInstalled ? why : null }],
      RETURN_PREPARE: [
        'return-handovers',
        {
          expectedVersion: v,
          conditionStatus: l.conditionStatus,
          conditionNote: why,
          attachmentIds: files,
        },
      ],
      RETURN_CONFIRM: [
        'return-confirmations',
        { expectedVersion: v, handoverId: pending.value?.id, remark: why },
      ],
      CUSTODY_TRANSFER: ['custody-transfers', { ...body, toUserId: target.value }],
      REPORT: [
        'incidents',
        { expectedVersion: v, type: kind.value, description: why, attachmentIds: files },
      ],
    };
    if (commands[op.value]) {
      const [path, payload] = commands[op.value];
      await change(base + path, payload);
    } else if (op.value.startsWith('REVIEW_'))
      await change('/incidents/' + incident.value.id + '/reviews', {
        expectedVersion: incident.value.version,
        expectedLoanVersion: v,
        accepted: op.value === 'REVIEW_ACCEPT',
        remark: why,
      });
    else
      await change('/incidents/' + incident.value.id + '/records', {
        expectedVersion: incident.value.version,
        action: op.value,
        content: why,
        attachmentIds: files,
        ...(op.value === 'ASSIGN' ? { assignedTo: curator ? target.value : auth.user.id } : {}),
        ...(op.value === 'SUBMIT_REVIEW'
          ? { resolution: resolution.value, resultCondition: condition.value }
          : {}),
      });
    op.value = '';
    message.value = '已记录';
    emit('updated');
  });
}
function displayNote(note) {
  if (!note || !note.startsWith('{')) return note;
  try {
    const proposal = JSON.parse(note);
    if (
      typeof proposal.content === 'string' &&
      ['RESTORE', 'RETURN'].includes(proposal.resolution)
    ) {
      const condition = { NORMAL: '正常', MAINTENANCE: '维护中', RETIRED: '退役' }[
        proposal.resultCondition
      ];
      return [
        proposal.content,
        proposal.resolution === 'RESTORE' ? '恢复展览' : '转待归还',
        condition,
      ]
        .filter(Boolean)
        .join(' · ');
    }
  } catch {
    /* Earlier records also contain ordinary free text. */
  }
  return note;
}
function discardPhoto() {
  if (photoURL.value) URL.revokeObjectURL(photoURL.value);
  photoURL.value = '';
}
async function viewPhoto(f) {
  await execute(async () => {
    discardPhoto();
    const res = await fetch(
      (import.meta.env.VITE_API_BASE_URL || '') + '/api/files/' + f.id + '/content',
      { headers: { Authorization: 'Bearer ' + auth.token }, cache: 'no-store' }
    );
    if (!res.ok) throw Error('当前无法查看此附件');
    photoURL.value = URL.createObjectURL(await res.blob());
    photoName.value = f.originalName;
  });
}
onBeforeUnmount(discardPhoto);
</script>
<template>
  <section class="desk-paper record-ops">
    <h2>交接与处理</h2>
    <p v-if="returnReady && returnNeedsUpdate" class="desk-meta">
      实物物况已更新，现场人员需重新登记归还交接，物主随后可确认收件。
    </p>
    <div v-if="incident" class="incident-sheet">
      <strong>异常 · {{ translations[incident.status] }}</strong>
      <p>{{ incident.description }}</p>
      <p v-if="incident.resolutionNote">
        处置提案：{{ incident.resolutionNote }} ·
        {{
          { NORMAL: '正常', MAINTENANCE: '维护中', RETIRED: '退役' }[incident.resolutionCondition]
        }}
      </p>
    </div>
    <form v-if="actions.length" class="desk-form" @submit.prevent="submit">
      <label>
        下一步
        <select v-model="op" required>
          <option disabled value="">选择操作</option>
          <option v-for="a in actions" :key="a" :value="a">{{ displayAction[a] }}</option>
        </select>
      </label>
      <template v-if="op">
        <label v-if="op === 'REPORT'">
          异常类型
          <select v-model="kind">
            <option value="DAMAGE">损坏</option>
            <option value="MISSING_PART">缺件</option>
            <option value="OTHER">其他</option>
          </select>
        </label>
        <label v-if="op === 'CUSTODY_TRANSFER' || (op === 'ASSIGN' && curator)">
          接手人
          <select v-model="target" required>
            <option disabled value="">选择本展成员</option>
            <option :value="show.curatorId">负责策展人</option>
            <option v-for="s in staff" :key="s.id" :value="s.id">{{ s.displayName }}</option>
          </select>
        </label>
        <label v-if="op === 'SUBMIT_REVIEW'">
          处置方式
          <select v-model="resolution">
            <option value="RETURN">转待归还</option>
            <option value="RESTORE">恢复展览</option>
          </select>
        </label>
        <p v-if="op === 'RETURN_PREPARE'" class="desk-meta">
          本次登记物况为「{{ conditionLabels[loan.conditionStatus] }}」。如与现场不符，请先报告异常。
        </p>
        <label v-if="op === 'SUBMIT_REVIEW'">
          交接物况
          <select v-model="condition">
            <option value="NORMAL">正常</option>
            <option value="MAINTENANCE">维护中</option>
            <option value="RETIRED">退役</option>
          </select>
        </label>
        <label v-if="['REPORT', 'RECEIVE', 'RETURN_PREPARE', 'NOTE'].includes(op)">
          现场图片（可选）
          <input
            type="file"
            accept="image/png,image/jpeg,image/webp"
            @change="image = $event.target.files[0]"
          />
        </label>
        <label>
          {{ op === 'WITHDRAW' && loan.isInstalled ? '确认实际撤下并记录原因' : '处理说明' }}
          <textarea v-model="note" required maxlength="500"></textarea>
        </label>
        <button class="btn small" :disabled="busy">{{ displayAction[op] }}</button>
      </template>
    </form>
    <p v-else class="desk-meta">当前身份在此状态下可查阅记录。</p>
    <p v-if="error" role="alert">
      {{ error }}
      <button @click="emit('updated')">刷新档案</button>
    </p>
    <p v-if="message" role="status">{{ message }}</p>
    <template v-if="loan.photos?.some((f) => f.purpose !== 'HANDOVER')">
      <h3>现场附件</h3>
      <button
        v-for="f in loan.photos.filter((f) => f.purpose !== 'HANDOVER')"
        class="desk-chip"
        :key="f.id"
        @click="viewPhoto(f)"
      >
        {{ f.originalName }} ↗
      </button>
      <div v-if="photoURL">
        <img class="proof-photo" :src="photoURL" :alt="photoName" />
        <button @click="discardPhoto">收起图片</button>
      </div>
    </template>
    <h3>流转时间线</h3>
    <ol class="ledger">
      <li v-for="ev in timeline?.records" :key="ev.kind + ev.recordId">
        <small>{{ String(ev.happenedAt).replace('T', ' ') }} · 操作人 #{{ ev.actorId }}</small>
        <strong>
          {{
            translations[ev.action] ||
            {
              SUBMITTED: '待确认',
              APPROVED: '已批准',
              RECEIVED: '已接收',
              INSTALLED: '已安装',
              ON_DISPLAY: '展出中',
              EXCEPTION: '异常处理中',
              RETURN_PENDING: '待归还',
              RETURNED: '已归还',
              RETURN: '归还交接',
              CANCELLED: '已取消',
              REJECTED: '已拒绝',
            }[ev.action] ||
            ev.action
          }}
        </strong>
        <p>{{ displayNote(ev.note) }}</p>
      </li>
    </ol>
    <div v-if="timeline?.total > 8" class="desk-buttons">
      <button
        :disabled="busy || eventPage <= 1"
        @click="
          execute(async () => {
            eventPage--;
            await load();
          })
        "
      >
        ← 上一页
      </button>
      <span>{{ eventPage }} / {{ Math.ceil(timeline.total / 8) }}</span>
      <button
        :disabled="busy || eventPage * 8 >= timeline.total"
        @click="
          execute(async () => {
            eventPage++;
            await load();
          })
        "
      >
        下一页 →
      </button>
    </div>
  </section>
</template>
