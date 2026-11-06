<script setup>
import { computed, onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import ShowOverview from './ShowOverview.vue';
import { auth, statuses, dateRange } from '../api';
import { change, chinaDate, read, records, upload, useOperation } from '../studio';
const route = useRoute();
const operations = ref(null),
  states = ref(null);
const role = auth.user.role,
  curator = role === 'CURATOR',
  provider = role === 'PROVIDER';
const exhibits = ref([]),
  venues = ref([]),
  staff = ref([]),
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
const search = ref('');
const filteredShows = computed(() =>
  shows.value.filter((e) => (e.title + ' ' + e.venueName).includes(search.value.trim()))
);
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
  show.value = result;
  [loans.value, states.value, operations.value] = await Promise.all([
    records('/loans?exhibitionId=' + id),
    read('/statistics/loan-states?exhibitionId=' + id),
    read('/statistics/operations?exhibitionId=' + id),
  ]);
  if (!provider) {
    if (['COLLECTING', 'READY'].includes(result.status))
      ready.value = await read('/exhibitions/' + id + '/readiness');
    members.value = (result.staffUserIds || []).map(String);
  }
}
async function refresh() {
  shows.value = await records('/exhibitions');
  if (!shows.value.some((e) => String(e.id) === String(chosen.value)))
    chosen.value = shows.value[0]?.id || '';
  await loadShow();
}
onMounted(() =>
  execute(async () => {
    if (provider) exhibits.value = await records('/exhibits');
    if (curator) {
      venues.value = await records('/venues');
      staff.value = await records('/staff-candidates');
    }
    await refresh();
  })
);
function begin(existing) {
  editing.value = true;
  cover.value = null;
  form.value = existing
    ? { ...show.value }
    : {
        title: '',
        venueId: venues.value[0]?.id,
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
        <button v-if="curator" @click="begin(false)">＋ 新展览</button>
      </div>
      <label class="desk-search">
        <span>查找展览</span>
        <input type="search" v-model="search" placeholder="展览或场地名称" />
      </label>
      <p v-if="search && !filteredShows.length">没有匹配的展览。</p>
      <button
        class="index-row"
        v-for="e in filteredShows"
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
        <span>
          {{ e.title }}
          <small>{{ e.venueName }}</small>
        </span>
        <span>↗</span>
      </button>
      <p v-if="!shows.length && !busy">暂无展览。</p>
    </aside>
    <section class="desk-paper">
      <form v-if="editing" @submit.prevent="saveShow" class="desk-form">
        <h2>{{ form.id ? '编辑展览' : '创建展览' }}</h2>
        <label>
          主题
          <input v-model="form.title" required maxlength="160" />
        </label>
        <label>
          场地
          <select v-model="form.venueId" required>
            <option v-for="v in venues" :value="v.id" :key="v.id">{{ v.name }}</option>
          </select>
        </label>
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
          <div>
            <span class="status" :data-status="show.status">{{ statuses[show.status] }}</span>
            <h2>{{ show.title }}</h2>
          </div>
          <button
            v-if="curator && ['DRAFT', 'COLLECTING'].includes(show.status)"
            @click="begin(true)"
          >
            编辑
          </button>
        </header>
        <p class="desk-meta">
          {{ dateRange(show.openingDate, show.closingDate) }} · 归还期限 {{ show.returnDueDate }}
        </p>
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
          <label>
            我的实物
            <select v-model="piece" required>
              <option value="" disabled>选择实物</option>
              <option
                v-for="x in exhibits.filter((x) => x.enabled && x.conditionStatus === 'NORMAL')"
                :key="x.id"
                :value="x.id"
              >
                {{ x.code }} · {{ x.widthMm }} × {{ x.heightMm }} mm
              </option>
            </select>
          </label>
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
        <h3>借展记录</h3>
        <p v-if="!loans.length">这场展览还没有你可查看的借展记录。</p>
        <RouterLink class="desk-line" v-for="l in loans" :key="l.id" :to="'/loans/' + l.id">
          <span>
            <strong>{{ l.artworkTitle }}</strong>
            <small>{{ l.exhibitCode }} · {{ l.providerName }}</small>
          </span>
          <span>{{ statuses[l.status] }} ↗</span>
        </RouterLink>
        <details v-if="curator">
          <summary>现场成员</summary>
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
