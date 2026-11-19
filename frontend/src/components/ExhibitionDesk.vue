<script setup>
import { computed, onMounted, onBeforeUnmount, ref } from 'vue';
import { useRoute } from 'vue-router';
import { downloadLoanPage } from '../export';
import ShowOverview from './ShowOverview.vue';
import ExhibitionCover from './ExhibitionCover.vue';
import { auth, statuses, dateRange } from '../api';
import { change, chinaDate, read, readPage, upload, useOperation } from '../studio';
import PageControls from './PageControls.vue';
import RemoteSelect from './RemoteSelect.vue';
import IllustratedAction from './IllustratedAction.vue';
const showPage = ref(null), loanPage = ref(null), staffPage = ref(null), staffKeyword = ref('');
const route = useRoute();
const operations = ref(null),
  states = ref(null);
const role = auth.user.role,
  curator = role === 'CURATOR',
  provider = role === 'PROVIDER';
const staff = ref([]),
  shows = ref([]),
  chosen = ref(String(route.query.show || '')),
  show = ref(null),
  loans = ref([]);
const ready = ref(null),
  members = ref([]),
  piece = ref(''),
  memo = ref(''),
  reason = ref(''),
  action = ref('');
const editing = ref(false),
  form = ref({}),
  cover = ref(null);
const { execute, busy, error, message } = useOperation();
const { execute: queryStaff, busy: staffLoading, error: staffError } = useOperation();
const search = ref(''), showStatus = ref(''), loanStatus = ref(''), loanMode = ref('table');
const showStates = ['DRAFT','COLLECTING','READY','ON_DISPLAY','DISMANTLING','ENDED','CANCELLED'];
const loanStates = ['SUBMITTED','APPROVED','RECEIVED','INSTALLED','ON_DISPLAY','RETURN_PENDING','RETURNED','EXCEPTION','REJECTED','CANCELLED'];
const moves = {
  DRAFT: [
    ['PUBLISH', '开放征集'],
    ['CANCEL', '取消展览'],
  ],
  COLLECTING: [
    ['MARK_READY', '标记就绪'],
    ['START_DISMANTLING', '提前撤展'],
    ['CANCEL', '取消展览'],
  ],
  READY: [
    ['START', '正式开展'],
    ['REOPEN', '重新筹备'],
    ['START_DISMANTLING', '提前撤展'],
  ],
  ON_DISPLAY: [['START_DISMANTLING', '开始撤展']],
  DISMANTLING: [['END', '结束展览']],
};
const choices = computed(() => moves[show.value?.status] || []);
async function loadShow() {
  loanStatus.value = '';
  show.value = null;
  loans.value = [];
  operations.value = null;
  states.value = null;
  ready.value = null;
  reason.value = '';
  action.value = '';
  if (!chosen.value) return;
  const id = chosen.value;
  const result = await read('/exhibitions/' + id);
  [loans.value, states.value, operations.value] = await Promise.all([
    readPage('/loans?exhibitionId=' + id, 1).then(data => { loanPage.value = data; return data.records; }),
    read('/statistics/loan-states?exhibitionId=' + id),
    read('/statistics/operations?exhibitionId=' + id),
  ]);
  if (!provider) {
    if (['COLLECTING', 'READY'].includes(result.status))
      ready.value = await read('/exhibitions/' + id + '/readiness');
    members.value = (result.staffUserIds || []).map(String);
  }
  show.value = result;
}
async function loadShows(page = 1) {
  showPage.value = await readPage('/exhibitions', page, 10, { keyword: search.value.trim(), status: showStatus.value });
  shows.value = showPage.value.records;
}
async function loadLoans(page = 1) {
  loanPage.value = await readPage('/loans?exhibitionId=' + chosen.value, page, 10, { status: loanStatus.value });
  loans.value = loanPage.value.records;
}
async function loadStaff(page = 1) {
  staffPage.value = await readPage('/staff-candidates', page, 10, { keyword: staffKeyword.value.trim() });
  staff.value = staffPage.value.records;
}
async function refresh() {
  await loadShows(showPage.value?.page || 1);
  if (!chosen.value) chosen.value = shows.value[0]?.id || '';
  await loadShow();
}
onMounted(() => execute(refresh));
function onAssistantApplied(event) {
  if (String(event.detail) === String(chosen.value) && !editing.value) execute(refresh);
}
onMounted(() => window.addEventListener('yiri:assistant-applied', onAssistantApplied));
onBeforeUnmount(() => window.removeEventListener('yiri:assistant-applied', onAssistantApplied));
function begin(existing) {
  editing.value = true;
  cover.value = null;
  form.value = existing
    ? { ...show.value }
    : {
        title: '',
        venueId: '',
        entryDate: chinaDate(),
        openingDate: chinaDate(),
        closingDate: chinaDate(),
        returnDueDate: chinaDate(),
        introduction: '',
      };
}
function saveShow() {
  execute(async () => {
    const f = form.value;
    let body = {
      title: f.title,
      venueId: f.venueId,
      introduction: f.introduction,
      entryDate: f.entryDate,
      openingDate: f.openingDate,
      closingDate: f.closingDate,
      returnDueDate: f.returnDueDate,
    };
    if (cover.value) body.coverAttachmentId = await upload(cover.value, 'EXHIBITION_COVER');
    if (f.id) body.expectedVersion = f.version;
    const result = await change(
      '/exhibitions' + (f.id ? '/' + f.id : ''),
      body,
      f.id ? 'PATCH' : 'POST'
    );
    chosen.value = result.id;
    editing.value = false;
    await refresh();
    message.value = '展览资料已保存';
  });
}
function perform(path, body, method, label) {
  execute(async () => {
    await change(path, body, method);
    await refresh();
    message.value = label;
  });
}
</script>
<template>
  <div class="desk-grid">
    <aside class="desk-index">
      <div class="desk-heading">
        <h2>{{ provider ? '征集与参展' : '展览目录' }}</h2>
      </div>
      <IllustratedAction v-if="curator" compact label="＋ 新展览" description="主题、展期与空间" :disabled="busy" @click="begin(false)" />
      <form class="desk-search-form" @submit.prevent="execute(() => loadShows(1))">
        <input type="search" v-model="search" aria-label="查找展览" placeholder="展览或场地名称" maxlength="160" />
        <button :disabled="busy">查找</button>
      </form>
      <label class="directory-filter">展览阶段
        <select aria-label="展览阶段筛选" v-model="showStatus" :disabled="busy" @change="execute(() => loadShows(1))"><option value="">全部阶段</option><option v-for="state in showStates" :key="state" :value="state">{{ statuses[state] }}</option></select>
      </label>
      <p v-if="search && !shows.length && !busy">没有匹配的展览。</p>
      <button
        class="index-row exhibition-index-row"
        v-for="e in shows"
        :key="e.id"
        :aria-current="String(e.id) === String(chosen)"
        @click="
          execute(async () => {
            editing = false;
            chosen = e.id;
            await loadShow();
          })
        "
      >
        <ExhibitionCover :path="e.coverUrl" :title="e.title" thumbnail />
        <span class="index-label">
          {{ e.title }}
          <small>{{ e.venueName }}</small>
        </span>
        <span>↗</span>
      </button>
      <p v-if="!shows.length && !search && !busy">暂无展览。</p>
      <PageControls :data="showPage" :busy="busy" label="展览目录分页" @page="n => execute(() => loadShows(n))" />
    </aside>
    <section class="desk-paper">
      <form v-if="editing" @submit.prevent="saveShow" class="desk-form">
        <h2>{{ form.id ? '编辑展览' : '创建展览' }}</h2>
        <label>
          主题
          <input v-model="form.title" required maxlength="160" />
        </label>
        <RemoteSelect v-model="form.venueId" path="/venues?enabled=true" label="场地" :initial-label="form.venueName" required />
        <label
          v-for="[k, t] in [
            ['entryDate', '入场'],
            ['openingDate', '开幕'],
            ['closingDate', '闭展'],
            ['returnDueDate', '归还期限'],
          ]"
          :key="k"
        >
          {{ t }}
          <input v-model="form[k]" type="date" required />
        </label>
        <label>
          介绍
          <textarea v-model="form.introduction"></textarea>
        </label>
        <label>
          公开封面
          <input
            type="file"
            accept="image/png,image/jpeg,image/webp"
            @change="cover = $event.target.files[0]"
          />
        </label>
        <div class="desk-buttons">
          <button class="btn small" :disabled="busy">保存展览</button>
          <button type="button" @click="editing = false">收起</button>
        </div>
      </form>
      <template v-else-if="show">
        <header class="desk-heading show-heading">
          <div class="show-heading-copy">
            <span class="status" :data-status="show.status">{{ statuses[show.status] }}</span>
            <h2>{{ show.title }}</h2>
            <p class="show-venue">{{ show.venueName }}</p>
            <p class="desk-meta">{{ dateRange(show.openingDate, show.closingDate) }}</p>
            <p class="desk-meta">归还期限 {{ show.returnDueDate }}</p>
            <button v-if="curator && ['DRAFT', 'COLLECTING'].includes(show.status)" @click="begin(true)">编辑展览</button>
          </div>
          <ExhibitionCover :path="show.coverUrl" :title="show.title" eager />
        </header>
        <form
          v-if="provider && show.status === 'COLLECTING'"
          class="desk-form"
          @submit.prevent="
            perform(
              '/loans',
              {
                exhibitionId: show.id,
                exhibitId: piece,
                entryDate: show.entryDate,
                returnDueDate: show.returnDueDate,
                note: memo,
              },
              'POST',
              '借展申请已提交'
            )
          "
        >
          <h3>提交借展</h3>
          <p>提交即确认借期 {{ dateRange(show.entryDate, show.returnDueDate) }}。</p>
          <RemoteSelect v-model="piece" path="/exhibits?conditionStatus=NORMAL" label="我的实物" :searchable="false" required
            :item-label="x => x.code + ' · ' + x.widthMm + ' × ' + x.heightMm + ' mm'" />
          <label>
            申请备注
            <input v-model="memo" maxlength="1000" />
          </label>
          <button class="btn small" :disabled="busy">提交申请</button>
        </form>
        <RouterLink
          v-if="!provider"
          class="floor-link"
          :to="'/studio/exhibitions/' + show.id + '/plan'"
        >
          打开二维布展图 ↗
        </RouterLink>
        <ShowOverview :show="show" :ready="ready" :operations="operations" :states="states" />
        <header class="loan-section-heading"><h3>借展记录 <span v-if="loanPage">{{ loanPage.total }}</span></h3>
          <button class="export-button" :disabled="busy || !loans.length" @click="downloadLoanPage(loans, show.title, loanPage.page)">导出本页 CSV</button>
        </header>
        <div class="loan-toolbar">
          <label>借展状态 <select aria-label="借展状态" v-model="loanStatus" :disabled="busy" @change="execute(() => loadLoans(1))"><option value="">全部状态</option><option v-for="state in loanStates" :key="state" :value="state">{{ statuses[state] }}</option></select></label>
          <div class="view-toggle" role="group" aria-label="借展记录显示方式">
            <button :aria-pressed="loanMode === 'table'" @click="loanMode = 'table'">表格</button><button :aria-pressed="loanMode === 'list'" @click="loanMode = 'list'">清单</button>
          </div>
        </div>
        <p v-if="!loans.length" class="records-empty">{{ loanStatus ? '当前状态下没有借展记录，可切换其他状态。' : '这场展览还没有你可查看的借展记录。' }}</p>
        <div v-else-if="loanMode === 'table'" class="loan-table-scroll" tabindex="0" aria-label="借展记录表格，可横向滚动">
          <table class="loan-register"><thead><tr><th scope="col">作品 / 实物</th><th scope="col">提供者</th><th scope="col">状态</th><th scope="col">归还期限</th></tr></thead>
          <tbody><tr v-for="l in loans" :key="l.id"><td><RouterLink :to="'/loans/' + l.id">{{ l.artworkTitle }}</RouterLink><small>{{ l.exhibitCode }}</small></td><td>{{ l.providerName }}</td><td><span class="status" :data-status="l.status">{{ statuses[l.status] }}</span></td><td>{{ l.returnDueDate }}</td></tr></tbody></table>
        </div>
        <template v-else>
        <RouterLink class="desk-line" v-for="l in loans" :key="l.id" :to="'/loans/' + l.id">
          <span>
            <strong>{{ l.artworkTitle }}</strong>
            <small>{{ l.exhibitCode }} · {{ l.providerName }}</small>
          </span>
          <span>{{ statuses[l.status] }} ↗</span>
        </RouterLink>
        </template>
        <PageControls :data="loanPage" :busy="busy" label="借展记录分页" @page="n => execute(() => loadLoans(n))" />
        <details v-if="curator" @toggle="$event.target.open && !staffPage && queryStaff(() => loadStaff())">
          <summary>现场成员 · 已选 {{ members.length }} 人</summary>
          <form class="desk-search-form" @submit.prevent="queryStaff(() => loadStaff(1))">
            <input v-model="staffKeyword" aria-label="查找现场人员" placeholder="输入姓名查找" maxlength="160" />
            <button :disabled="staffLoading">查找</button>
          </form>
          <p v-if="staffLoading" role="status">正在读取现场人员…</p>
          <p v-if="staffError" role="alert">{{ staffError }} <button type="button" @click="queryStaff(() => loadStaff())">重新读取人员</button></p>
          <form
            class="desk-form"
            @submit.prevent="
              perform(
                '/exhibitions/' + chosen + '/members',
                { expectedVersion: show.version, staffUserIds: members },
                'PUT',
                '现场成员已更新'
              )
            "
          >
            <label v-for="s in staff" :key="s.id">
              <input type="checkbox" v-model="members" :value="String(s.id)" />
              {{ s.displayName }}
            </label>
            <PageControls :data="staffPage" :busy="staffLoading" label="现场人员分页" @page="n => queryStaff(() => loadStaff(n))" />
            <p class="remote-hint">切换页码保留已选成员，保存时更新全部选择。</p>
            <button class="btn small" :disabled="busy">保存成员</button>
          </form>
        </details>
        <form
          v-if="curator && choices.length"
          class="desk-form"
          @submit.prevent="
            perform(
              '/exhibitions/' + chosen + '/transitions',
              { expectedVersion: show.version, action, reason },
              'POST',
              '展览状态已更新'
            )
          "
        >
          <h3>展览状态</h3>
          <label>
            操作
            <select v-model="action" required>
              <option value="" disabled>选择下一步</option>
              <option v-for="[key, name] in choices" :value="key" :key="key">{{ name }}</option>
            </select>
          </label>
          <label>
            备注
            <input required v-model="reason" maxlength="500" />
          </label>
          <button class="btn small" :disabled="busy">确认操作</button>
        </form>
      </template>
      <p v-if="busy" role="status">正在读取或保存…</p>
      <p v-if="message" role="status">{{ message }}</p>
      <p v-if="error" role="alert">
        {{ error }}
        <button @click="execute(refresh)">重新读取</button>
      </p>
    </section>
  </div>
</template>
