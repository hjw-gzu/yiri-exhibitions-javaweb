<script setup>
import { computed, inject, onBeforeUnmount, onMounted, reactive, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { loanListQuery, loanStatuses, readLoanFilters } from '../loanListQuery';
import { auth, request, restoreSession, roles, statuses, dateLabel, dateRange } from '../api';
import AccountDesk from '../components/AccountDesk.vue';
import AsyncState from '../components/AsyncState.vue';
import IllustratedAction from '../components/IllustratedAction.vue';
import ExhibitionCover from '../components/ExhibitionCover.vue';
const route = useRoute();
const assistantMount = inject('assistantMount');
const router = useRouter();
const tab = computed(() => {
  const name = route.query.tab;
  if (name === 'users') return auth.user?.role === 'ADMIN' ? 'users' : 'overview';
  return ['loans', 'exhibitions', 'account'].includes(name) ? name : 'overview';
});
const filters = computed(() => readLoanFilters(route.query));
const draft = reactive(readLoanFilters(route.query));
const role = computed(() => auth.user?.role);
const entry = computed(() => ({
  CURATOR: ['我要策展', '新建展览，或接着上次的进度办展', '/studio?start=1'],
  PROVIDER: ['整理我的作品', '登记作品与实物，再选择一场展览参加', '/studio?tab=inventory'],
  STAFF: ['处理现场任务', '查看接收、安装、异常与归还交接', '/studio?tab=shows'],
  ADMIN: ['管理合作场地', '维护空间、展位与可用尺寸', '/studio?tab=inventory'],
})[role.value] || ['进入展览协作', '查看与你相关的记录', '/studio']);
const roleCopy = computed(
  () =>
    ({
      PROVIDER: [
        '作品提供者工作台',
        '从自己的作品出发，关注每次借展与归还。',
        '可查看公开征集与本人参与的展览；借展记录仅显示自己的单据。',
      ],
      CURATOR: [
        '策展人工作台',
        '把筹备中的每个细节，慢慢安排妥当。',
        '仅显示你负责的展览及相关借展记录。',
      ],
      STAFF: [
        '现场工作台',
        '每一次接收与交接，都有清楚的来路。',
        '仅显示分配给你的展览及其相关借展记录。',
      ],
      ADMIN: [
        '管理工作台',
        '照顾好协作的秩序，让展览顺利发生。',
        '当前为管理审计视角，业务查询不会代替物主确认。',
      ],
    })[role.value] || ['我的工作台', '', '']
);
const modules = reactive({
  exhibitions: { data: null, loading: true, error: '' },
  loans: { data: null, loading: true, error: '' },
  states: { data: null, loading: true, error: '' },
  operations: { data: null, loading: true, error: '' },
  users: { data: null, loading: false, error: '' },
});
const controllers = new Map();
async function load(key, path) {
  controllers.get(key)?.abort();
  const controller = new AbortController();
  controllers.set(key, controller);
  modules[key].loading = true;
  modules[key].error = '';
  try {
    const data = await request(path, { authenticated: true, signal: controller.signal });
    if (controllers.get(key) === controller) {
      modules[key].data = data;
      return data;
    }
  } catch (error) {
    if (error.name !== 'AbortError') modules[key].error = error.message;
  } finally {
    if (controllers.get(key) === controller) modules[key].loading = false;
  }
}
async function loadLoans() {
  const { keyword, status, overdue, page } = filters.value;
  const query = new URLSearchParams({ page, pageSize: 8 });
  if (keyword) query.set('keyword', keyword);
  if (status) query.set('status', status);
  if (overdue) query.set('overdue', 'true');
  const result = await load('loans', '/loans?' + query);
  if (result && tab.value === 'loans' && page > 1 && result.records.length === 0) {
    const lastPage = Math.max(1, Math.ceil(result.total / result.pageSize));
    if (lastPage < page) {
      await router.replace({ path: '/workspace', query: loanListQuery({ keyword, status, overdue, page: lastPage }) });
    }
  }
}
function showLoans(selection = {}, page = 1) {
  const target = { path: '/workspace', query: loanListQuery({ ...selection, page }) };
  if (router.resolve(target).fullPath === route.fullPath) return loadLoans();
  return router.push(target);
}
function loadExhibitions(page = 1) {
  return load('exhibitions', '/exhibitions?' + new URLSearchParams({ page, pageSize: 6 }));
}
async function refresh() {
  if (!auth.user) await restoreSession(true);
  if (!auth.user) return;
  await Promise.all([
    loadExhibitions(),
    load('states', '/statistics/loan-states'),
    load('operations', '/statistics/operations'),
  ]);
}
function switchTab(name) {
  return router.push({ path: '/workspace', query: name === 'overview' ? {} : { tab: name } });
}
watch(() => route.fullPath, () => {
  if (route.path === '/workspace' && tab.value === 'loans') {
    Object.assign(draft, filters.value);
    loadLoans();
  }
}, { immediate: true });
const stateRows = computed(() =>
  (modules.states.data?.states || []).filter((row) => row.count > 0)
);
const totalLoans = computed(() => modules.states.data?.total || 0);
onMounted(refresh);
onBeforeUnmount(() => controllers.forEach((controller) => controller.abort()));
</script>
<template>
  <div class="workspace shell">
    <aside class="workspace-sidebar">
      <div class="sidebar-identity">
        <span class="avatar large">{{ auth.user?.displayName?.slice(0, 1) || '一' }}</span>
        <div>
          <strong>{{ auth.user?.displayName || '正在读取身份' }}</strong>
          <small>{{ roles[role] || '身份验证中' }}</small>
        </div>
      </div>
      <nav aria-label="工作台导航">
        <RouterLink class="desk-entry" to="/studio">{{ {CURATOR:'我要策展', PROVIDER:'我要参展',STAFF:'现场执行',ADMIN:'场地管理'}[role] || '展览协作' }} ↗</RouterLink>
        <button :class="{ selected: tab === 'overview' }" :aria-current="tab === 'overview' ? 'page' : undefined" @click="switchTab('overview')">
          <span aria-hidden="true">◫</span>
          工作概览
        </button>
        <button :class="{ selected: tab === 'exhibitions' }" :aria-current="tab === 'exhibitions' ? 'page' : undefined" @click="switchTab('exhibitions')">
          <span aria-hidden="true">▱</span>
          {{ role === 'PROVIDER' ? '征集与参展' : '展览清单' }}
        </button>
        <button :class="{ selected: tab === 'loans' }" :aria-current="tab === 'loans' ? 'page' : undefined" @click="switchTab('loans')">
          <span aria-hidden="true">↔</span>
          借展记录
        </button>
        <button
          v-if="role === 'ADMIN'"
          :class="{ selected: tab === 'users' }" :aria-current="tab === 'users' ? 'page' : undefined"
          @click="switchTab('users')"
        >
          <span aria-hidden="true">◎</span>
          账号权限
        </button>
        <button :class="{ selected: tab === 'account' }" :aria-current="tab === 'account' ? 'page' : undefined" @click="switchTab('account')">
          <span aria-hidden="true">◌</span>
          我的身份
        </button>
      </nav>
    </aside>
    <section class="workspace-content">
      <div class="workspace-heading" :class="{ 'workspace-heading-overview': tab === 'overview' }">
        <div>
          <h1>
            {{
              tab === 'overview'
                ? `你好，${auth.user?.displayName || '朋友'}。`
                : {
                    exhibitions: role === 'PROVIDER' ? '征集与参展' : '展览清单',
                    loans: '借展记录',
                    users: '账号权限',
                    account: '我的身份',
                  }[tab]
            }}
          </h1>
          <p>{{ tab === 'overview' ? roleCopy[1] : roleCopy[2] }}</p>
        </div>
        <div v-if="auth.user" class="workspace-heading-actions">
          <div ref="assistantMount"></div>
          <button
            v-if="tab === 'overview'"
            class="btn outline small"
            @click="refresh"
            :disabled="modules.exhibitions.loading"
          >
            刷新数据 ↻
          </button>
        </div>
      </div>
      <div v-if="!auth.user" class="async-state error-state" role="alert">
        <h3>暂时无法读取你的身份</h3>
        <p>{{ auth.error || '请重新登录后再试。' }}</p>
        <button class="btn small" @click="refresh">重新验证 ↻</button>
      </div>
      <template v-else>
        <template v-if="tab === 'overview'">
          <div class="workspace-actions">
            <IllustratedAction :to="entry[2]" image="/art/editorial/landscape.webp" :label="entry[0]" :description="entry[1]" />
            <IllustratedAction to="/guide" image="/art/editorial/flowers-and-birds.webp" label="完成一次策展" description="七步操作指南，从资料录入到物主签收" />
          </div>
          <AsyncState
            :loading="modules.operations.loading"
            :error="modules.operations.error"
            @retry="load('operations', '/statistics/operations')"
          >
            <div class="metric-row">
              <div>
                <span>全部借展单</span>
                <strong>{{ modules.operations.data?.total ?? '—' }}</strong>
                <small>当前身份可见范围</small>
              </div>
              <div>
                <span>已接收</span>
                <strong>{{ modules.operations.data?.received ?? '—' }}</strong>
                <small>存在接收记录的单据</small>
              </div>
              <div>
                <span>已归还</span>
                <strong>{{ modules.operations.data?.returned ?? '—' }}</strong>
                <small>物主已确认归还</small>
              </div>
              <div>
                <span>未结异常</span>
                <strong class="accent-text">
                  {{ modules.operations.data?.openIncidents ?? '—' }}
                </strong>
                <small>仍需处理或物主复核</small>
              </div>
            </div>
            <div class="return-followup" :class="{ 'has-overdue': modules.operations.data?.overdue > 0 }">
              <div><h2>归还跟进</h2><p>已接收、超过约定日期且尚未签收的实物</p></div>
              <RouterLink class="text-link" :to="{ path: '/workspace', query: loanListQuery({ overdue: true }) }">查看超期借展（{{ modules.operations.data?.overdue ?? 0 }}）<span aria-hidden="true"> →</span></RouterLink>
            </div>
          </AsyncState>
          <div class="workspace-columns">
            <div>
              <div class="subheading">
                <h2>{{ role === 'PROVIDER' ? '征集与参展' : '当前展览' }}</h2>
                <button class="text-link" @click="switchTab('exhibitions')">查看全部 →</button>
              </div>
              <AsyncState
                :loading="modules.exhibitions.loading"
                :error="modules.exhibitions.error"
                :empty="!modules.exhibitions.data?.records?.length"
                :empty-title="role === 'PROVIDER' ? '暂无公开征集或参展记录' : '还没有相关展览'"
                :empty-text="
                  role === 'PROVIDER'
                    ? '公开征集与本人参与的展览会在这里出现。'
                    : '参与或负责的展览会在这里出现。'
                "
                @retry="loadExhibitions()"
              >
                <div class="compact-exhibitions">
                  <article
                    v-for="item in modules.exhibitions.data.records.slice(0, 4)"
                    :key="item.id"
                  >
                    <ExhibitionCover :path="item.coverUrl" :title="item.title" thumbnail />
                    <div>
                      <h3><RouterLink :to="{ path: '/studio', query: { show: item.id } }">{{ item.title }}</RouterLink></h3>
                      <p>{{ item.venueName }} · {{ dateLabel(item.openingDate) }}</p>
                    </div>
                    <span class="status" :data-status="item.status">
                      {{ statuses[item.status] }}
                    </span>
                  </article>
                </div>
              </AsyncState>
            </div>
            <div>
              <div class="subheading">
                <h2>借展状态</h2>
                <span class="micro-label">{{ totalLoans }} 单</span>
              </div>
              <AsyncState
                :loading="modules.states.loading"
                :error="modules.states.error"
                :empty="!stateRows.length"
                empty-title="暂无借展状态"
                empty-text="有借展记录后，这里会呈现真实进度。"
                @retry="load('states', '/statistics/loan-states')"
              >
                <div class="state-distribution">
                  <RouterLink
                    v-for="item in stateRows" :key="item.status" class="state-link"
                    :data-state="item.status"
                    :to="{ path: '/workspace', query: loanListQuery({ status: item.status }) }"
                    :aria-label="`查看${statuses[item.status] || item.status}的借展记录，共 ${item.count} 单`"
                  >
                    <span>{{ statuses[item.status] || item.status }}</span>
                    <div class="state-bar" v-reveal aria-hidden="true">
                      <i :style="{ width: `${(item.count / Math.max(totalLoans, 1)) * 100}%` }"></i>
                    </div>
                    <strong>{{ item.count }}</strong>
                    <svg viewBox="0 0 20 20" aria-hidden="true"><path d="M4 10h12m-5-5 5 5-5 5"/></svg>
                  </RouterLink>
                </div>
              </AsyncState>
            </div>
          </div>
        </template>
        <template v-if="tab === 'exhibitions'">
          <AsyncState
            :loading="modules.exhibitions.loading"
            :error="modules.exhibitions.error"
            :empty="!modules.exhibitions.data?.records?.length"
            :empty-title="role === 'PROVIDER' ? '暂无公开征集或参展记录' : '还没有相关展览'"
            :empty-text="
              role === 'PROVIDER'
                ? '公开征集与本人参与的展览会在这里出现；借展单仍只显示自己的记录。'
                : '系统只展示你有权查看的展览。'
            "
            @retry="loadExhibitions()"
          >
            <div class="data-table-wrap">
              <table class="data-table">
                <thead>
                  <tr>
                    <th>展览</th>
                    <th>场地</th>
                    <th>展出日期</th>
                    <th>状态</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="item in modules.exhibitions.data.records" :key="item.id">
                    <td>
                      <RouterLink class="text-link" :to="{ path: '/studio', query: { show: item.id } }">{{ item.title }}</RouterLink>
                      <small>{{ item.code }}</small>
                    </td>
                    <td>{{ item.venueName }}</td>
                    <td>{{ dateRange(item.openingDate, item.closingDate) }}</td>
                    <td>
                      <span class="status" :data-status="item.status">
                        {{ statuses[item.status] }}
                      </span>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
            <div class="pagination">
              <button
                class="text-button"
                :disabled="modules.exhibitions.data.page <= 1"
                @click="loadExhibitions(modules.exhibitions.data.page - 1)"
              >
                ← 上一页
              </button>
              <span>
                共 {{ modules.exhibitions.data.total }} 场 · 第
                {{ modules.exhibitions.data.page }} 页
              </span>
              <button
                class="text-button"
                :disabled="modules.exhibitions.data.page * 6 >= modules.exhibitions.data.total"
                @click="loadExhibitions(modules.exhibitions.data.page + 1)"
              >
                下一页 →
              </button>
            </div>
          </AsyncState>
          <p class="module-footnote">
            点击展览名称可进入协作详情。创建展览、安排成员和推进状态，请进入 <RouterLink class="text-link" to="/studio?tab=shows">展览协作</RouterLink>。
          </p>
        </template>
        <template v-if="tab === 'loans'">
          <form class="workspace-filters" @submit.prevent="showLoans(draft)">
            <div class="loan-search">
              <label for="loan-keyword">搜索借展</label>
              <input
                id="loan-keyword"
                v-model="draft.keyword"
                placeholder="作品、实物编号或单号"
                maxlength="100"
              />
            </div>
            <div>
              <label for="loan-status">借展状态</label>
              <select id="loan-status" v-model="draft.status">
                <option value="">全部状态</option>
                <option v-for="value in loanStatuses" :key="value" :value="value">{{ statuses[value] }}</option>
              </select>
            </div>
            <div>
              <label for="loan-due-filter">归还期限筛选</label>
              <select id="loan-due-filter" v-model="draft.overdue">
                <option :value="false">全部期限</option>
                <option :value="true">仅超期未还</option>
              </select>
            </div>
            <button class="btn small" :disabled="modules.loans.loading">查询</button>
          </form>
          <div v-if="filters.overdue || filters.keyword || filters.status" class="loan-filter-summary">
            <span v-if="filters.overdue">超期未归还，按归还期限由早到晚排列</span>
            <span v-else>当前筛选结果</span>
            <button class="text-link" @click="showLoans()">清除筛选</button>
          </div>
          <AsyncState
            :loading="modules.loans.loading"
            :error="modules.loans.error"
            :empty="!modules.loans.data?.records?.length"
            :empty-title="filters.overdue ? '当前条件下没有超期借展' : '暂时没有匹配的借展记录'"
            :empty-text="filters.overdue ? '已由物主签收的实物会自动移出跟进清单。' : '可以更换条件查询，或查看其他展览。'"
            @retry="loadLoans()"
          >
            <div class="data-table-wrap">
              <table class="data-table workspace-loan-table" aria-label="借展记录">
                <thead>
                  <tr>
                    <th scope="col">作品与单据</th>
                    <th>关联展览</th>
                    <th>提供者</th>
                    <th>归还期限</th>
                    <th>状态</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="item in modules.loans.data.records" :key="item.id">
                    <td>
                      <strong>{{ item.artworkTitle }}</strong>
                      <small>{{ item.orderNo }} / {{ item.exhibitCode }}</small>
                      <RouterLink class="record-detail-link" :to="{ path: `/loans/${item.id}`, query: loanListQuery(filters) }">
                        查看记录
                        <span aria-hidden="true">↗</span>
                      </RouterLink>
                    </td>
                    <td data-label="关联展览">{{ item.exhibitionTitle }}</td>
                    <td data-label="提供者">{{ item.providerName }}<small v-if="filters.overdue">当前保管人 · {{ item.custodianName }}</small></td>
                    <td data-label="归还期限">{{ dateLabel(item.returnDueDate) }}</td>
                    <td>
                      <span class="status" :data-status="item.status">
                        {{ statuses[item.status] }}
                      </span>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
            <div class="pagination">
              <button
                class="text-button"
                :disabled="modules.loans.data.page <= 1"
                @click="showLoans(filters, modules.loans.data.page - 1)"
              >
                ← 上一页
              </button>
              <span>
                共 {{ modules.loans.data.total }} 单 · 第 {{ modules.loans.data.page }} 页
              </span>
              <button
                class="text-button"
                :disabled="modules.loans.data.page * 8 >= modules.loans.data.total"
                @click="showLoans(filters, modules.loans.data.page + 1)"
              >
                下一页 →
              </button>
            </div>
          </AsyncState>
          <p class="module-footnote">打开一条记录，查看流转历史并办理当前角色负责的事项。</p>
        </template>
        <template v-if="tab === 'users' && role === 'ADMIN'">
          <AccountDesk />
        </template>
        <template v-if="tab === 'account'">
          <div class="account-panel">
            <span class="avatar extra-large">{{ auth.user.displayName.slice(0, 1) }}</span>
            <div>
              <h2>{{ auth.user.displayName }}</h2>
              <span class="status">{{ roles[auth.user.role] }}</span>
            </div>
          </div>
          <dl class="account-facts">
            <div>
              <dt>登录账号</dt>
              <dd>{{ auth.user.username }}</dd>
            </div>
            <div>
              <dt>用户编号</dt>
              <dd>{{ auth.user.id }}</dd>
            </div>
            <div>
              <dt>账号状态</dt>
              <dd>{{ auth.user.enabled ? '已启用' : '已停用' }}</dd>
            </div>
            <div>
              <dt>数据范围</dt>
              <dd>{{ roleCopy[2] }}</dd>
            </div>
          </dl>
          <p class="module-footnote">
            身份来自当前登录验证。需要其他角色时，请由管理员按实际职责分配。
          </p>
        </template>
      </template>
    </section>
  </div>
</template>

<style scoped>
.return-followup, .loan-filter-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: .7rem 1.5rem;
}
.return-followup { border-left: 3px solid #82917b; padding: .8rem 1.1rem; margin: 0 0 1.8rem; background: #ebeee4; }
.return-followup.has-overdue { border-color: #a55439; background: #f1e8da; }
.return-followup h2 { margin: 0; font: 500 1.2rem/1.5 var(--serif); }
.return-followup p, .loan-filter-summary { margin: .35rem 0; color: var(--muted); font-size: var(--text-meta); }
.return-followup .text-link { min-height: 44px; padding-block: 0; }
.state-distribution { padding-block: 0; }
.state-link {
  display: grid; grid-template-columns: 6em minmax(12px, 1fr) minmax(2ch, auto) 16px;
  align-items: center; gap: 10px; min-height: 44px;
  font-size: var(--text-meta); border-bottom: 1px solid var(--line);
}
.state-link > span, .state-link > strong { width: auto; }
.state-link > strong { font-variant-numeric: tabular-nums; }
.state-link svg { width: 16px; fill: none; stroke: currentColor; stroke-width: 1.4; color: var(--green); }
.state-link:is(:hover, :focus-visible) { color: var(--green); background: #ebeee5; }
.state-link[data-state='EXCEPTION'] .state-bar i { background: #a55439; }
@media (prefers-reduced-motion: no-preference) {
  .state-link svg { transition: transform 160ms var(--ease-ui); }
  .state-link:is(:hover, :focus-visible) svg { transform: translateX(2px); }
}
.loan-filter-summary { padding-bottom: .7rem; }
@media (max-width: 700px) {
  .workspace-loan-table { display: block; min-width: 0; }
  .workspace-loan-table thead {
    position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%);
  }
  .workspace-loan-table tbody { display: block; }
  .workspace-loan-table tr {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(6rem, auto);
    grid-template-areas: "work status" "show due" "people people";
    gap: .65rem 1rem;
    padding: 1rem .75rem;
    border-bottom: 1px solid var(--line);
  }
  .workspace-loan-table td { padding: 0; border: 0; white-space: normal; overflow-wrap: anywhere; }
  .workspace-loan-table td:first-child { grid-area: work; }
  .workspace-loan-table td:nth-child(2) { grid-area: show; }
  .workspace-loan-table td:nth-child(3) { grid-area: people; }
  .workspace-loan-table td:nth-child(4) { grid-area: due; font-variant-numeric: tabular-nums; }
  .workspace-loan-table td:last-child { grid-area: status; }
  .workspace-loan-table [data-label]::before {
    content: attr(data-label); display: block; color: var(--muted); font-size: var(--text-meta);
  }
}
</style>
