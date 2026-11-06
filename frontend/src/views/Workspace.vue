<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue';
import { useRoute } from 'vue-router';
import { auth, request, restoreSession, roles, statuses, dateLabel, dateRange } from '../api';
import AccountDesk from '../components/AccountDesk.vue';
import AsyncState from '../components/AsyncState.vue';
const route = useRoute();
const tab = ref(route.query.tab === 'loans' ? 'loans' : 'overview');
const loanKeyword = ref('');
const loanStatus = ref('');
const role = computed(() => auth.user?.role);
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
    modules[key].data = await request(path, { authenticated: true, signal: controller.signal });
  } catch (error) {
    if (error.name !== 'AbortError') modules[key].error = error.message;
  } finally {
    if (controllers.get(key) === controller) modules[key].loading = false;
  }
}
function loadLoans(page = 1) {
  const query = new URLSearchParams({ page, pageSize: 8 });
  if (loanKeyword.value.trim()) query.set('keyword', loanKeyword.value.trim());
  if (loanStatus.value) query.set('status', loanStatus.value);
  return load('loans', '/loans?' + query);
}
function loadExhibitions(page = 1) {
  return load('exhibitions', '/exhibitions?' + new URLSearchParams({ page, pageSize: 6 }));
}
async function refresh() {
  if (!auth.user) await restoreSession(true);
  if (!auth.user) return;
  await Promise.all([
    loadExhibitions(),
    loadLoans(),
    load('states', '/statistics/loan-states'),
    load('operations', '/statistics/operations'),
  ]);
}
async function switchTab(name) {
  tab.value = name;
}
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
      <p class="sidebar-label">MY EXHIBITIONS</p>
      <nav aria-label="工作台导航">
        <RouterLink class="desk-entry" to="/studio">展览协作 ↗</RouterLink>
        <button :class="{ selected: tab === 'overview' }" @click="switchTab('overview')">
          <span aria-hidden="true">◫</span>
          工作概览
        </button>
        <button :class="{ selected: tab === 'exhibitions' }" @click="switchTab('exhibitions')">
          <span aria-hidden="true">▱</span>
          {{ role === 'PROVIDER' ? '征集与参展' : '展览清单' }}
        </button>
        <button :class="{ selected: tab === 'loans' }" @click="switchTab('loans')">
          <span aria-hidden="true">↔</span>
          借展记录
        </button>
        <button
          v-if="role === 'ADMIN'"
          :class="{ selected: tab === 'users' }"
          @click="switchTab('users')"
        >
          <span aria-hidden="true">◎</span>
          账号权限
        </button>
        <button :class="{ selected: tab === 'account' }" @click="switchTab('account')">
          <span aria-hidden="true">◌</span>
          我的身份
        </button>
      </nav>
    </aside>
    <section class="workspace-content">
      <div class="workspace-heading">
        <div>
          <p class="eyebrow">{{ roleCopy[0] }}</p>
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
        <button
          v-if="tab === 'overview'"
          class="btn outline small"
          @click="refresh"
          :disabled="modules.exhibitions.loading"
        >
          刷新数据 ↻
        </button>
      </div>
      <div v-if="!auth.user" class="async-state error-state" role="alert">
        <h3>暂时无法读取你的身份</h3>
        <p>{{ auth.error || '请重新登录后再试。' }}</p>
        <button class="btn small" @click="refresh">重新验证 ↻</button>
      </div>
      <template v-else>
        <template v-if="tab === 'overview'">
          <div class="workspace-highlight">
            <div>
              <p class="eyebrow">EVERY PIECE HAS A JOURNEY</p>
              <h2>
                从第一次交接，
                <br />
                到安心归还。
              </h2>
              <p>{{ roleCopy[2] }}</p>
            </div>
            <div class="highlight-graphic" aria-hidden="true">
              <span class="graphic-frame one"></span>
              <span class="graphic-frame two"></span>
              <i></i>
            </div>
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
                <small>{{ modules.operations.data?.overdue ?? 0 }} 单已超期未归还</small>
              </div>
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
                    v-for="(item, index) in modules.exhibitions.data.records.slice(0, 4)"
                    :key="item.id"
                  >
                    <span class="compact-index">{{ String(index + 1).padStart(2, '0') }}</span>
                    <div>
                      <h3>{{ item.title }}</h3>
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
                  <div v-for="item in stateRows" :key="item.status">
                    <span>{{ statuses[item.status] || item.status }}</span>
                    <div class="state-bar">
                      <i :style="{ width: `${(item.count / Math.max(totalLoans, 1)) * 100}%` }"></i>
                    </div>
                    <strong>{{ item.count }}</strong>
                  </div>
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
                      <strong>{{ item.title }}</strong>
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
            当前支持展览查询。创建、成员安排与状态操作将在后续业务阶段开放。
          </p>
        </template>
        <template v-if="tab === 'loans'">
          <form class="workspace-filters" @submit.prevent="loadLoans(1)">
            <label class="sr-only" for="loan-keyword">搜索借展</label>
            <input
              id="loan-keyword"
              v-model="loanKeyword"
              placeholder="搜索作品、实物编号或单号"
              maxlength="100"
            />
            <label class="sr-only" for="loan-status">借展状态</label>
            <select id="loan-status" v-model="loanStatus">
              <option value="">全部状态</option>
              <option
                v-for="value in [
                  'SUBMITTED',
                  'APPROVED',
                  'RECEIVED',
                  'INSTALLED',
                  'ON_DISPLAY',
                  'RETURN_PENDING',
                  'RETURNED',
                  'EXCEPTION',
                  'REJECTED',
                  'CANCELLED',
                ]"
                :key="value"
                :value="value"
              >
                {{ statuses[value] }}
              </option>
            </select>
            <button class="btn small" :disabled="modules.loans.loading">查询</button>
          </form>
          <AsyncState
            :loading="modules.loans.loading"
            :error="modules.loans.error"
            :empty="!modules.loans.data?.records?.length"
            empty-title="暂时没有匹配的借展记录"
            empty-text="可以更换条件查询，或查看其他展览。"
            @retry="loadLoans()"
          >
            <div class="data-table-wrap">
              <table class="data-table">
                <thead>
                  <tr>
                    <th>作品与单据</th>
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
                      <RouterLink class="record-detail-link" :to="`/loans/${item.id}`">
                        查看记录
                        <span aria-hidden="true">↗</span>
                      </RouterLink>
                    </td>
                    <td>{{ item.exhibitionTitle }}</td>
                    <td>{{ item.providerName }}</td>
                    <td>{{ dateLabel(item.returnDueDate) }}</td>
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
                @click="loadLoans(modules.loans.data.page - 1)"
              >
                ← 上一页
              </button>
              <span>
                共 {{ modules.loans.data.total }} 单 · 第 {{ modules.loans.data.page }} 页
              </span>
              <button
                class="text-button"
                :disabled="modules.loans.data.page * 8 >= modules.loans.data.total"
                @click="loadLoans(modules.loans.data.page + 1)"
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
              <p class="eyebrow">CURRENT IDENTITY</p>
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
