<script setup>
import { computed, nextTick, watch, onMounted, onBeforeUnmount, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { downloadLoanPage } from '../export';
import ShowOverview from './ShowOverview.vue';
import ExhibitionCover from './ExhibitionCover.vue';
import { auth, statuses, dateRange } from '../api';
import { change, chinaDate, read, readPage, upload, useOperation } from '../studio';
import PageControls from './PageControls.vue';
import RemoteSelect from './RemoteSelect.vue';
import ShowEditor from './ShowEditor.vue';
import InvitePrint from './InvitePrint.vue';
import {cue} from '../curation';
const router=useRouter();
const panel=ref(null), people=ref(null), invite=ref(null), transaction=ref(null), editorOriginal=ref(null);
const pathSteps=['建档','征集','布展','开展','归还','结展'];
defineExpose({begin,canCreate:computed(()=>!busy.value && !editing.value)});
function jump(el,selector){
  nextTick(()=>{
    const target=selector?el?.querySelector(selector):el;
    if(!target)return;
    target.focus({preventScroll:true});target.scrollIntoView({block:'start'});
  });
}

const showPage = ref(null), loanPage = ref(null), staffPage = ref(null), staffKeyword = ref('');
const route = useRoute();
const byArt=ref('');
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
const editing = ref(false);
const { execute, busy, error, message } = useOperation();
watch(error,value=>{if(value && !editing.value)jump(panel.value)});
const { execute: queryStaff, busy: staffLoading, error: staffError } = useOperation();
const search = ref(''), showStatus = ref(provider && route.query.collect==='1'?'COLLECTING':''), loanStatus = ref(''), loanMode = ref('table');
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
const counts=computed(()=>Object.fromEntries((states.value?.states || []).map(item=>[item.status,Number(item.count)])));
// 草稿封面不会出现在公开媒体接口，不能将空的 coverUrl 当作未上传。
const missingCovers=ref(new Set());
const task=computed(()=>show.value && cue({show:{...show.value,needsCover:missingCovers.value.has(String(show.value.id))},role,counts:counts.value,ready:ready.value,today:chinaDate()}));
const choices = computed(() => (moves[show.value?.status] || []).filter(([key])=>{
  if(key==='PUBLISH')return !missingCovers.value.has(String(show.value.id));
  if(key==='MARK_READY')return ready.value?.ready;
  if(key==='START')return ready.value?.ready && chinaDate()>=show.value.openingDate && chinaDate()<=show.value.closingDate;
  if(key==='CANCEL')return !Number(operations.value?.received);
  if(key==='START_DISMANTLING')return Number(operations.value?.received)>0 || show.value.status==='ON_DISPLAY';
  if(key==='END')return task.value.to==='END';
  return true;
}));
function openPeople(){people.value.open=true;jump(people.value,'summary')}
function transition(key){
  action.value=key;
  reason.value='';
  transaction.value.open=true;
  jump(transaction.value,'summary');
}
function follow(){
  const {to,filter,loanId}=task.value;
  if(to==='edit')return begin(true);
  if(to==='invite')return invite.value?.open();
  if(to==='apply')return jump(panel.value,'.apply-pane');
  if(to==='readiness')return jump(panel.value,'.readiness-panel');
  if(to==='plan')return router.push({path:'/studio/exhibitions/'+show.value.id+'/plan',query:{loan:loanId}});
  if(to==='loans')return execute(async()=>{loanStatus.value=filter;await loadLoans(1);jump(panel.value,'.loan-section-heading')});
  transition(to);
}
async function pick(item,scroll=true){
  editing.value=false;
  chosen.value=item?.id || '';
  await router.replace({path:'/studio',query:{tab:'shows',...(chosen.value?{show:chosen.value}:{})}});
  await loadShow();
  if(scroll)jump(panel.value);
}
async function filterPage(n){
  await loadShows(n);
  await pick(shows.value[0],false);
}
async function loadShow() {
  piece.value=''; byArt.value=''; memo.value='';loanPage.value=null;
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
  if (!chosen.value) chosen.value = shows.value.find(e=>!['ENDED','CANCELLED'].includes(e.status))?.id || shows.value[0]?.id || '';
  await loadShow();
}
onMounted(() => execute(refresh));
function onAssistantApplied(event) {
  if (String(event.detail) === String(chosen.value) && !editing.value) execute(refresh);
}
onMounted(() => window.addEventListener('yiri:assistant-applied', onAssistantApplied));
onBeforeUnmount(() => window.removeEventListener('yiri:assistant-applied', onAssistantApplied));
function begin(existing){
  if(busy.value || !curator)return;
  error.value='';message.value='';
  editorOriginal.value=existing?show.value:null;
  editing.value=true;
  jump(panel.value,'.curate-form');
}
function saveShow(f,cover) {
  execute(async () => {
    let body = {
      title: f.title,
      venueId: f.venueId,
      introduction: f.introduction,
      entryDate: f.entryDate,
      openingDate: f.openingDate,
      closingDate: f.closingDate,
      returnDueDate: f.returnDueDate,
    };
    if (cover) body.coverAttachmentId = await upload(cover, 'EXHIBITION_COVER');
    if (f.id) body.expectedVersion = f.version;
    const result = await change(
      '/exhibitions' + (f.id ? '/' + f.id : ''),
      body,
      f.id ? 'PATCH' : 'POST'
    );
    search.value=''; showStatus.value='';
    await loadShows(1);
    if(cover) missingCovers.value.delete(String(result.id));
    else if(!f.id) missingCovers.value.add(String(result.id));
    await pick(result);
    message.value = f.id?'展览资料已保存':'草稿已保存，尚未公开。';
  });
}
function perform(path, body, method, label) {
  execute(async () => {
    try { await change(path, body, method); }
    catch(e) {
      if(body.action==='PUBLISH' && /封面/.test(e.message)) missingCovers.value.add(String(chosen.value));
      throw e;
    }
    if(path.endsWith('/transitions')){search.value='';showStatus.value='';showPage.value=null}
    await refresh();
    message.value = label;
    if(path==='/loans'){loanStatus.value='SUBMITTED';await loadLoans(1);jump(panel.value,'.loan-section-heading')}
    else jump(panel.value);
  });
}
</script>
<template>
  <div class="desk-grid show-desk" :class="{'in-editor':editing}">
    <aside class="desk-index">
      <div class="desk-heading">
        <h2>{{ provider ? '征集与参展' : '展览目录' }}</h2>
      </div>
      <form class="desk-search-form" @submit.prevent="execute(() => filterPage(1))">
        <input type="search" v-model="search" aria-label="查找展览" placeholder="展览或场地名称" maxlength="160" />
        <button :disabled="busy">查找</button>
      </form>
      <label class="directory-filter">展览阶段
        <select aria-label="展览阶段筛选" v-model="showStatus" :disabled="busy" @change="execute(() => filterPage(1))"><option value="">全部阶段</option><option v-for="state in showStates" :key="state" :value="state">{{state==='COLLECTING'?'开放征集':statuses[state]}}</option></select>
      </label>
      <button v-if="search || showStatus" class="clear-show" :disabled="busy" @click="search='';showStatus='';execute(()=>filterPage(1))">清除筛选</button>
      <button
        class="index-row exhibition-index-row"
        v-for="e in shows"
        :key="e.id"
        :aria-current="String(e.id) === String(chosen)"
        :disabled="busy"
        @click="execute(()=>pick(e))"
      >
        <ExhibitionCover :path="e.coverUrl" :title="e.title" thumbnail />
        <span class="index-label">
          {{ e.title }}
          <small>{{e.status==='COLLECTING'?'征集中':statuses[e.status]}} · {{ e.venueName }}</small>
        </span>
        <span>↗</span>
      </button>
      <p v-if="!shows.length && !search && !busy">暂无展览。</p>
      <PageControls :data="showPage" :busy="busy" label="展览目录分页" @page="n => execute(() => filterPage(n))" />
    </aside>
    <section class="desk-paper" ref="panel" tabindex="-1">
      <p v-if="!editing && message" class="save-notice" role="status">{{message}}</p>
      <p v-if="!editing && error" role="alert">{{error}} <button @click="execute(refresh)">重新读取</button></p>
      <ShowEditor v-if="editing" :original="editorOriginal" :locked="!!(editorOriginal && operations?.total)" :error="error" :busy="busy" @save="saveShow" @close="editing=false;error='';jump(panel)" />
      <template v-else-if="show">
        <header class="desk-heading show-heading">
          <div class="show-heading-copy">
            <span class="status" :data-status="show.status">{{ statuses[show.status] }}</span>
            <h2>{{ show.title }}</h2>
            <p class="show-venue">{{ show.venueName }}</p>
            <p class="desk-meta">{{ dateRange(show.openingDate, show.closingDate) }}</p>
            <p class="desk-meta">归还期限 {{ show.returnDueDate }}</p>
            <div class="work-actions">
              <button v-if="curator && ['DRAFT', 'COLLECTING'].includes(show.status)" @click="begin(true)">编辑展览</button>
              <button v-if="curator && !['ENDED','CANCELLED'].includes(show.status)" @click="openPeople">现场成员 {{show.staffUserIds?.length || 0}}</button>
              <button v-if="curator && show.status==='COLLECTING' && show.coverUrl && task.to!=='invite'" @click="invite.open()">邀请函</button>
              <button v-if="curator && show.status==='DRAFT'" @click="transition('CANCEL')">作废草稿</button>
              <button :disabled="busy" @click="execute(refresh)">刷新进度</button>
            </div>
          </div>
          <figure v-if="show.status==='DRAFT'" class="desk-cover"><img src="/art/editorial/flowers-and-birds.webp" alt=""/><figcaption>{{task.to==='edit'?'请补充封面':'草稿 · 封面暂不公开'}}</figcaption></figure>
          <ExhibitionCover v-else :path="show.coverUrl" :title="show.title" eager />
        </header>
        <InvitePrint v-if="curator && show.status==='COLLECTING' && show.coverUrl" :show="show" ref="invite"/>
        <section v-if="task" class="route-book" aria-label="办展进度">
          <ol v-if="curator && task.step>=0" class="route-line" aria-label="策展步骤">
            <li v-for="(step,i) of pathSteps" :key="step" :class="{done:i<task.step}" :aria-current="i===task.step?'step':undefined"><b>0{{i+1}}</b>{{step}}</li>
          </ol>
          <div class="cue-band">
            <div><h3>{{task.title}}</h3><p>{{task.text}}</p></div>
            <button class="print-btn" :disabled="busy" @click="follow">{{task.button}} <span aria-hidden="true">→</span></button>
          </div>
        </section>
        <form
          v-if="provider && show.status === 'COLLECTING'"
          class="desk-form apply-pane" tabindex="-1"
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
          <RouterLink class="text-link" to="/studio?tab=inventory">去登记作品与实物 ↗</RouterLink>
          <p>提交即确认借期 {{ dateRange(show.entryDate, show.returnDueDate) }}。</p>
          <RemoteSelect v-model="byArt" path="/artworks" label="按作品查找（选填）" @update:model-value="piece=''" />
          <RemoteSelect v-model="piece" :path="'/exhibits?conditionStatus=NORMAL&freeFrom='+show.entryDate+'&freeTo='+show.returnDueDate+(byArt?'&artworkId='+byArt:'')" label="我的实物" :searchable="false" required
            :item-label="x => x.code + ' · ' + x.widthMm + ' × ' + x.heightMm + ' mm'" />
          <label>
            申请备注
            <input v-model="memo" maxlength="1000" />
          </label>
          <button class="btn small" :disabled="busy || !piece">提交申请</button>
        </form>
        <details ref="people" v-if="curator && !['ENDED','CANCELLED'].includes(show.status)" class="crew-pane" @toggle="$event.target.open && !staffPage && queryStaff(() => loadStaff())">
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
        <details v-if="curator && choices.length" class="crew-pane" ref="transaction">
          <summary>变更展览状态</summary>
          <form class="desk-form"
          @submit.prevent="
            perform(
              '/exhibitions/' + chosen + '/transitions',
              { expectedVersion: show.version, action, reason },
              'POST',
              '展览状态已更新'
            )
          "
        >
          <p v-if="action==='CANCEL'" class="transition-note">确认后展览将变为「已取消」，不能重新开放。保留原有单据和状态日志。</p>
          <p v-else-if="action" class="transition-note">请核对《{{show.title}}》的操作并填写原因，确认后写入状态日志。</p>
          <label>
            操作
            <select v-model="action" required>
              <option value="" disabled>选择下一步</option>
              <option v-for="[key, name] in choices" :value="key" :key="key">{{ name }}</option>
            </select>
          </label>
          <label>
            备注
            <input required v-model.trim="reason" maxlength="500" placeholder="填写本次操作原因" />
          </label>
          <button class="btn small" :disabled="busy || !action || !reason.trim()">确认操作</button>
        </form>
        </details>
        <RouterLink
          v-if="!provider"
          class="floor-link"
          :to="'/studio/exhibitions/' + show.id + '/plan'"
        >
          打开二维布展图 ↗
        </RouterLink>
        <ShowOverview :show="show" :ready="ready" :operations="operations" :states="states" />
        <p role="status" v-if="message==='借展申请已提交'" class="save-notice">已提交，等待策展人审批。点击作品名可查看借展单。</p>
        <header class="loan-section-heading" tabindex="-1"><h3>借展记录 <span v-if="loanPage">{{ loanPage.total }}</span></h3>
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
      </template>
      <p v-if="busy" role="status">正在读取或保存…</p>
      <div class="show-empty" v-if="!editing && !show && !error && !busy">
        <h3>{{ search || showStatus ? '没有匹配的展览' : '还没有可查看的展览' }}</h3>
        <p>{{search || showStatus?'试试清除筛选或更换关键词。':curator?'点击上方「新建展览」，先选好主题和场地。':'请稍后查看，或联系负责的策展人。'}}</p>
      </div>
    </section>
  </div>
</template>
