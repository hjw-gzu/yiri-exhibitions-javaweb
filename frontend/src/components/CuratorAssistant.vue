<script setup>
import { computed, inject, ref, watch, onBeforeUnmount, nextTick } from 'vue';
import { useRoute } from 'vue-router';
import { auth, request } from '../api';
import RemoteSelect from './RemoteSelect.vue';
import PageControls from './PageControls.vue';
import CuratorDoll from './CuratorDoll.vue';
import '../assistant.css';
import AgentChat from './AgentChat.vue';
const mode = ref('chat'), chat = ref(null), asking = ref(false);
function switchTo(next) {
  mode.value = next;
  if (next === 'chat') nextTick(() => chat.value?.focusBox());
}

const route = useRoute();
const assistantMount = inject('assistantMount');
const coverEntry = computed(() => route.path === '/');
const detailEntry = computed(() => route.path.startsWith('/exhibitions/'));
const workspaceEntry = computed(() => route.path === '/workspace');
const embeddedEntry = computed(() => coverEntry.value || workspaceEntry.value);
const dialog = ref(null), launcher = ref(null), opened = ref(false);
const busy = ref(false), loading = ref(false), adopting = ref(false), error = ref(''), notice = ref('');
const service = ref(null), context = ref(null), history = ref(null), draft = ref(null);
const exhibitionId = ref(''), kind = ref('PLAN'), chosen = ref([]), instruction = ref('');
// 运行配置可以指向不同模型，调用前明确显示实际提供者。
const modelName = computed(() => {
  const model = service.value?.model?.trim();
  return model === 'deepseek-v4-pro' ? 'DeepSeek V4 Pro' : model || '已配置的模型服务';
});
const title = ref(''), body = ref(''), section = ref('compose'), moving = ref(true);
const dollView = ref(null);
const curator = computed(() => auth.user?.role === 'CURATOR');
const sourceRows = computed(() => context.value?.sources || []);
const content = computed(() => parse(draft.value?.contentJson));
const snapshot = computed(() => parse(draft.value?.contextJson));
const canAccept = computed(() => draft.value?.status === 'GENERATED' && !busy.value && !adopting.value);
const busyAny = computed(() => busy.value || loading.value || adopting.value);
const statusName = { GENERATING: '正在准备', GENERATED: '待你审阅', ACCEPTED: '已采用', FAILED: '生成未完成' };
let controller, contextRequest = 0, returnFocus;
function parse(value) { try { return value ? JSON.parse(value) : null; } catch { return null; } }
function api(path, options = {}) { return request('/assistant' + path, { authenticated: true, ...options }); }
function safeLink(url) { return /^https:\/\/[^\s<>]+$/.test(url || '') ? url : ''; }
function initialShow() {
  return route.query.show || (/\/exhibitions\/\d+/.test(route.path) ? route.params.id : '') || '';
}
defineExpose({ open });
async function open(options = {}) {
  mode.value = 'chat';
  returnFocus = document.activeElement;
  opened.value = true;
  await nextTick(); dialog.value.showModal();
  chat.value?.start(options.promptText || '');
  if (!curator.value) return;
  error.value = '';
  try {
    service.value = await api('/status');
    if (!exhibitionId.value && initialShow()) exhibitionId.value = String(initialShow());
  } catch (e) { error.value = e.message; }
}
function close() {
  chat.value?.stop();
  const wasOpen = opened.value;
  dialog.value?.close(); opened.value = false;
  if (wasOpen) nextTick(() => (returnFocus?.isConnected ? returnFocus : launcher.value)?.focus());
}
async function loadHistory(page = 1) {
  if (!exhibitionId.value) return;
  const show = exhibitionId.value;
  const result = await api('/drafts?exhibitionId=' + show + '&page=' + page + '&pageSize=5');
  if (show === exhibitionId.value) history.value = result;
}
async function loadContext() {
  const ticket = ++contextRequest;
  context.value = null; draft.value = null; history.value = null; chosen.value = [];
  error.value = ''; notice.value = '';
  if (!exhibitionId.value || !curator.value) return;
  loading.value = true;
  try {
    const result = await api('/exhibitions/' + exhibitionId.value + '/context');
    if (ticket !== contextRequest) return;
    context.value = result;
    await loadHistory();
  } catch (e) { if (ticket === contextRequest) error.value = e.message; }
  finally { if (ticket === contextRequest) loading.value = false; }
}
watch(exhibitionId, loadContext);
watch(kind, () => { chosen.value = []; error.value = ''; });
watch(() => route.fullPath, () => { if (opened.value) close(); });
watch(() => auth.user?.id, () => {
  controller?.abort(); contextRequest++; close(); exhibitionId.value = ''; context.value = null;
  history.value = null; draft.value = null; instruction.value = ''; service.value = null;
});
function choose(id, checked) {
  chosen.value = kind.value === 'LABEL' ? (checked ? [id] : [])
    : checked ? [...chosen.value, id] : chosen.value.filter(x => x !== id);
}
function showDraft(value) {
  draft.value = value;
  const saved = parse(value.acceptedJson) || parse(value.contentJson);
  title.value = saved?.title || ''; body.value = saved?.body || '';
  section.value = 'compose';
}
async function generate() {
  if (busyAny.value) return;
  busy.value = true; error.value = ''; notice.value = ''; draft.value = null;
  controller = new AbortController();
  try {
    const value = await api('/drafts', { method: 'POST', timeoutMs: 80000, signal: controller.signal,
      body: { requestKey: crypto.randomUUID(), exhibitionId: exhibitionId.value,
        kind: kind.value, loanIds: chosen.value, instruction: instruction.value.trim() } });
    showDraft(value);
    if (value.status === 'GENERATING') notice.value = '草稿正在准备，请稍后在历史记录中刷新查看。';
    await loadHistory();
  } catch (e) {
    if (e.name !== 'AbortError') {
      error.value = e.message + (e.code === 'NETWORK_ERROR' ? ' 如请求已提交，可先刷新历史记录查看结果。' : '');
      await loadHistory().catch(() => {});
    }
  } finally { busy.value = false; }
}
async function accept() {
  if (!canAccept.value) return;
  const actorId = auth.user?.id;
  adopting.value = true; error.value = ''; notice.value = '';
  try {
    const e = snapshot.value.exhibition;
    const accepted = await api('/drafts/' + draft.value.id + '/acceptance', { method: 'POST', body: {
      expectedVersion: e.version, expectedLayoutVersion: e.layoutVersion,
      title: title.value.trim(), body: body.value.trim() } });
    if (auth.user?.id !== actorId) return;
    showDraft(accepted);
    notice.value = draft.value.kind === 'PLAN' ? '已保存到展览标题与介绍。' : '已保存到二维布展中的作品展签。';
    context.value = await api('/exhibitions/' + exhibitionId.value + '/context');
    await loadHistory();
    window.dispatchEvent(new CustomEvent('yiri:assistant-applied', { detail: exhibitionId.value }));
  } catch (e) { error.value = e.message; }
  finally { adopting.value = false; }
}
function downloadDraft() {
  const text = title.value + '\n\n' + body.value + '\n\n资料来源\n' + (snapshot.value?.sources || [])
    .map(x => `${x.title} · ${x.authorName}\n${x.sourceCredit || ''}\n${x.sourceUrl || ''}`).join('\n\n');
  const url = URL.createObjectURL(new Blob([text], { type: 'text/plain;charset=utf-8' }));
  const a = document.createElement('a'); a.href = url; a.download = '一日策展-策展草稿.txt'; a.click(); URL.revokeObjectURL(url);
}
async function refreshHistory(page = history.value?.page || 1) {
  error.value = ''; try { await loadHistory(page); } catch (e) { error.value = e.message; }
}
onBeforeUnmount(() => controller?.abort());
</script>

<template>
  <Teleport :to="assistantMount || 'body'" :disabled="!assistantMount || !embeddedEntry">
    <div v-if="!route.meta.guestOnly && !coverEntry && !detailEntry && (!workspaceEntry || assistantMount)"
      :class="workspaceEntry ? 'assistant-inline' : 'assistant-footer shell'">
      <button ref="launcher" type="button" class="btn outline small assistant-launch" @click="open">
        小一策展助理 <span aria-hidden="true">↗</span>
      </button>
    </div>
    <section v-else-if="(coverEntry && assistantMount) || detailEntry" class="assistant-entry shell"
      :class="{ 'cover-assistant': coverEntry, 'detail-assistant': detailEntry }" aria-label="小一策展助理">
      <button class="assistant-entry-doll" aria-label="和立体小一打个招呼" @click="open">
        <CuratorDoll v-if="!opened" :paused="!moving" />
      </button>
      <div class="assistant-entry-copy">
        <h2>策展助理 · 小一</h2>
        <p>查展、问借展、写展签</p>
        <button class="assistant-entry-motion" :aria-pressed="!moving" @click="moving = !moving">{{ moving ? '暂停动作' : '开启动作' }}</button>
      </div>
      <button ref="launcher" class="assistant-entry-action" aria-label="打开小一策展助理" aria-haspopup="dialog" @click="open">
        <span>找小一</span>
        <span class="assistant-entry-arrow" aria-hidden="true">
          <svg viewBox="0 0 24 24"><path d="M4 12h15m-6-6 6 6-6 6" /></svg>
        </span>
      </button>
    </section>
  </Teleport>
  <dialog ref="dialog" class="assistant-panel" :class="{ 'ask-mode': mode === 'chat' }" aria-labelledby="assistant-title" @cancel.prevent="close" @close="opened = false">
    <div class="assistant-top">
      <button class="assistant-mascot" aria-label="向小一打招呼" @click="dollView?.greet()"><CuratorDoll v-if="opened" ref="dollView" :reading="busy || asking" :paused="!moving" /></button>
      <div v-if="mode === 'chat'" class="agent-name"><h2 id="assistant-title">问小一</h2><p>一日策展  /  看展与借展服务</p></div>
      <div v-else><h2 id="assistant-title">和小一一起策展</h2><p>{{ busy ? '我在整理作品资料，请稍等一会儿。' : '从一个想法，到一份可以落笔的展览。' }}</p></div>
      <button v-if="curator && mode === 'chat'" class="draft-switch" :disabled="asking" @click="switchTo('draft')">策展草稿 ↗</button>
      <button class="assistant-close" aria-label="关闭策展助理" @click="close"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="m6 6 12 12M18 6 6 18" /></svg></button>
    </div>
    <AgentChat ref="chat" v-show="mode === 'chat'" @reading="asking = $event" @close="close" @draft="switchTo('draft')" />
    <div v-if="mode === 'draft'" class="assistant-scroll">
      <button class="back-to-agent" @click="switchTo('chat')">← 返回小一对话</button>
      <div class="assistant-welcome" v-if="!curator">
        <h3>作品、空间，还有你的想法。</h3>
        <p>小一可以根据已批准的借展作品，和策展人一起起草展览介绍、打磨作品展签。每份文案都能编辑，再由策展人确认采用。</p>
        <p v-if="auth.user">当前账号是{{ auth.user.role === 'PROVIDER' ? '作品提供者' : auth.user.role === 'STAFF' ? '现场工作人员' : '管理员' }}，生成与采用功能由负责展览的策展人使用。</p>
        <RouterLink v-else class="btn" to="/login" @click="close">登录策展账号</RouterLink>
        <RouterLink to="/guide" @click="close">先看看策展指南</RouterLink>
      </div>
      <template v-else>
        <p class="assistant-connection" v-if="service && !service.configured">小一的工作台已准备好，等待连接模型服务。配置完成后即可生成文案。</p>
        <p class="assistant-model" v-else-if="service">{{ modelName }} · 每人最近 24 小时最多 {{ service.dailyLimit }} 次</p>
        <fieldset class="assistant-selection" :disabled="busyAny">
          <RemoteSelect v-model="exhibitionId" path="/exhibitions" label="要筹备的展览" />
        </fieldset>
        <p v-if="loading" role="status">正在翻阅展览档案…</p>
        <template v-if="context">
          <div class="assistant-tabs" role="group" aria-label="助理工作区">
            <button :aria-pressed="section === 'compose'" @click="section = 'compose'">写一份草稿</button>
            <button :aria-pressed="section === 'history'" @click="section = 'history'; refreshHistory()">历史记录</button>
          </div>
          <form v-if="section === 'compose' && !draft" class="assistant-form" @submit.prevent="generate">
            <fieldset :disabled="busyAny">
              <legend>这次，想一起完成什么？</legend>
              <div class="assistant-kind"><label><input type="radio" v-model="kind" value="PLAN" /> 展览标题与介绍</label><label><input type="radio" v-model="kind" value="LABEL" /> 作品展签</label></div>
              <p class="assistant-hint">{{ kind === 'LABEL' ? '选择一件已安排展位、尚未安装的作品。' : '选出这次的作品，最多 12 件。' }}</p>
              <div v-if="!sourceRows.length" class="assistant-empty">还没有已批准的借展作品。先在展览协作中确认借展，小一就有资料可读了。</div>
              <div class="assistant-sources" v-else>
                <label v-for="s in sourceRows" :key="s.loanId" class="assistant-source" :class="{ selected: chosen.includes(s.loanId) }">
                  <input type="checkbox" :checked="chosen.includes(s.loanId)" :disabled="kind === 'LABEL' ? !s.assigned || s.installed : chosen.length >= 12 && !chosen.includes(s.loanId)" @change="choose(s.loanId, $event.target.checked)" />
                  <span>{{ s.title }}<small>{{ s.authorName }}<template v-if="kind === 'LABEL' && !s.assigned"> · 尚未安排展位</template><template v-else-if="kind === 'LABEL' && s.installed"> · 已安装</template></small></span>
                </label>
              </div>
              <label class="assistant-field">说说你的策展想法<textarea v-model="instruction" required maxlength="1000" rows="4" placeholder="例如：面向第一次看展的邻里，以窗外风景为线索，写得温柔、易读，适合周末慢慢逛。" /></label>
            </fieldset>
            <p class="assistant-hint">生成时会将所选作品文字资料、展览信息与这段想法发送给 {{ modelName }}。生成文案需你核对后采用。</p>
            <button class="btn" :disabled="!service?.configured || !chosen.length || !instruction.trim() || busyAny">{{ busy ? '小一正在准备…' : '请小一起草' }}</button>
            <p v-if="busy" class="assistant-progress" role="status">正在整理资料与文案。你可以收起面板，稍后在这里查看结果。</p>
          </form>
          <section v-else-if="section === 'compose' && draft" class="assistant-result">
            <div class="assistant-result-heading"><h3>{{ draft.kind === 'PLAN' ? '展览文案草稿' : '作品展签草稿' }}</h3><span>{{ statusName[draft.status] }}</span></div>
            <template v-if="content">
              <p class="assistant-rationale">{{ content.rationale }}</p>
              <form @submit.prevent="accept">
                <label class="assistant-field">{{ draft.kind === 'PLAN' ? '展览标题' : '作品名称' }}<input v-model="title" maxlength="160" required :readonly="!canAccept || draft.kind === 'LABEL'" /></label>
                <label class="assistant-field">{{ draft.kind === 'PLAN' ? '展览介绍' : '展签正文' }}<textarea v-model="body" :maxlength="draft.kind === 'PLAN' ? 4000 : 1000" rows="9" required :readonly="!canAccept" /></label>
                <details class="assistant-reference"><summary>核对引用资料 · {{ snapshot?.sources.length }} 件作品</summary><article v-for="s in snapshot?.sources" :key="s.loanId"><strong>{{ s.title }} · {{ s.authorName }}</strong><p>{{ s.description }}</p><p>{{ s.sourceCredit }}</p><a v-if="safeLink(s.sourceUrl)" :href="safeLink(s.sourceUrl)" target="_blank" rel="noopener noreferrer">查看原始藏品资料</a></article></details>
                <p class="assistant-hint" v-if="canAccept">{{ draft.kind === 'PLAN' ? '确认后将替换这场展览的标题与介绍，原始草稿保留在历史记录中。' : '确认后将替换该作品的展签，沿用现有展位与业务校验。' }}</p>
                <div class="assistant-result-actions"><button v-if="canAccept || adopting" class="btn" :disabled="adopting">{{ adopting ? '正在保存…' : draft.kind === 'PLAN' ? '确认采用为展览介绍' : '确认采用为作品展签' }}</button><button type="button" @click="downloadDraft">下载文案</button></div>
              </form>
              <RouterLink v-if="draft.status === 'ACCEPTED'" :to="draft.kind === 'PLAN' ? '/studio?tab=shows&show=' + exhibitionId : '/studio/exhibitions/' + exhibitionId + '/plan'" @click="close">查看已保存的{{ draft.kind === 'PLAN' ? '展览' : '展签' }}</RouterLink>
            </template>
            <p v-else>{{ draft.status === 'GENERATING' ? '还在准备中，请稍后刷新历史记录。' : '这次没有生成完整文案。可以保留想法，再试一次。' }}</p>
            <button type="button" class="assistant-new" :disabled="busyAny" @click="draft = null; notice = ''; error = ''">再写一份草稿</button>
          </section>
          <section v-else class="assistant-history">
            <div class="assistant-result-heading"><h3>我的草稿册</h3><button @click="refreshHistory()">刷新</button></div>
            <p v-if="!history?.total">第一份想法，会从这里留下记录。</p>
            <button v-for="d in history?.records" :key="d.id" class="assistant-history-row" @click="showDraft(d)"><span>{{ d.kind === 'PLAN' ? '展览方案' : '作品展签' }}<small>{{ d.createdAt?.replace('T', ' ').slice(0, 16) }}</small></span><span>{{ statusName[d.status] }}</span></button>
            <PageControls v-if="history" :data="history" label="草稿历史分页" @page="refreshHistory" />
          </section>
        </template>
        <p v-if="error" class="assistant-error" role="alert">{{ error }}</p><p v-if="notice" class="assistant-notice" role="status">{{ notice }}</p>
      </template>
    </div>
    <div class="assistant-bottom"><span>{{ mode === 'chat' ? '审批和签收由本人确认' : '小一 · 一日策展的立体伙伴' }}</span><button :aria-pressed="!moving" @click="moving = !moving">{{ moving ? '暂停动作' : '开启动作' }}</button></div>
  </dialog>
</template>
<style scoped>
.assistant-entry.cover-assistant,
.assistant-entry.detail-assistant {
  display: grid; grid-template-columns: auto minmax(0,1fr) auto; gap: 12px;
  padding: 0 14px 0 0; align-items: center; border-block: 1px solid #b9c2ad;
}
.assistant-entry.cover-assistant { width: 100%; margin: 0; }
.cover-assistant .assistant-entry-doll {
  grid-row: auto;
  width: auto;
  height: clamp(138px, 10.6vw, 164px);
  aspect-ratio: 0.86;
}
.cover-assistant .assistant-entry-copy, .detail-assistant .assistant-entry-copy { align-self: center; }
.cover-assistant h2, .detail-assistant h2 { font-size: 18px; line-height: 1.4; margin: 0; }
.cover-assistant p, .detail-assistant p { margin-top: 3px; font-size: 13px; line-height: 1.45; }
.cover-assistant .assistant-entry-motion, .detail-assistant .assistant-entry-motion {
  margin: 0; padding: 3px 0; min-height: 28px; border: 0; font-size: 12px; text-decoration: underline; text-underline-offset: 3px;
}
.cover-assistant .assistant-entry-action, .detail-assistant .assistant-entry-action {
  grid-column: auto; justify-self: end; align-self: center; margin: 0;
}
.assistant-entry.detail-assistant { margin-block: 24px 40px; }
.detail-assistant .assistant-entry-doll { grid-row: auto; width: 62px; height: 85px; }
@media (720px <= width < 1000px) {
  .assistant-entry.cover-assistant { grid-template-columns: auto minmax(0, 1fr); gap: 4px 12px; }
  .cover-assistant .assistant-entry-doll { grid-row: span 2; height: 132px; }
  .cover-assistant .assistant-entry-copy { align-self: end; }
  .cover-assistant .assistant-entry-action { justify-self: start; align-self: start; }
}
@media (max-width: 719px) {
  .assistant-entry.cover-assistant { position: relative; width: clamp(80px,22vw,112px); display: flex; flex-direction: column; gap: 0; padding: 0; border: 0; background: transparent; }
  .cover-assistant .assistant-entry-doll { width: 100%; height: clamp(100px, 26.5vw, 138px); }
  .cover-assistant h2, .cover-assistant p { display: none; }
  .cover-assistant .assistant-entry-action { order: 1; gap: 4px; padding-inline: 8px 6px; }
  .cover-assistant .assistant-entry-arrow { width: 18px; height: 18px; }
  .cover-assistant .assistant-entry-copy { order: 2; }
  .cover-assistant .assistant-entry-motion { min-height: 32px; }
  .cover-assistant .assistant-entry-action svg { width: 14px; height: 14px; }
}
</style>
