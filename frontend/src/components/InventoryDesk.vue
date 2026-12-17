<script setup>
import { ref, onMounted, computed, nextTick } from 'vue';
import { auth } from '../api';
import { read, readPage, upload, change, useOperation } from '../studio';
import PageControls from './PageControls.vue';
const panel=ref(null);
defineExpose({begin,canCreate:computed(()=>!busy.value && !mode.value)});
function focusPanel(){
 nextTick(()=>{
   const formPanel=panel.value?.querySelector('.inventory-form');
   (formPanel || panel.value)?.scrollIntoView({block:'start'});
   formPanel?.querySelector('input:not([type=checkbox])')?.focus({preventScroll:true});
 })
}
const parentPage = ref(null), childPage = ref(null), keyword = ref(''), selectedParent = ref(null);
const admin = computed(() => auth.user.role === 'ADMIN');
const parents = ref([]),
  children = ref([]),
  selected = ref(''),
  mode = ref(''),
  image = ref(null);
const { busy, error, message, execute } = useOperation();
const form = ref({});
const parent = computed(() => selectedParent.value);
async function loadChildren(page = 1) {
  childPage.value = null;
  if (!selected.value) { children.value = []; return; }
  if (admin.value) children.value = (await read('/venues/' + selected.value + '/slots')).map(x => x.slot);
  else {
    childPage.value = await readPage('/exhibits?artworkId=' + selected.value, page);
    children.value = childPage.value.records;
  }
}
async function loadParents(page = 1) {
  parentPage.value = await readPage(admin.value ? '/venues' : '/artworks', page, 10, { keyword: keyword.value.trim() });
  parents.value = parentPage.value.records;
}
// 搜索、切页或删除后同步右侧选中项，避免在空结果上继续编辑旧作品。
async function showPage(page) {
  await loadParents(page);
  const row = parents.value[0];
  mode.value = '';
  selectedParent.value = row || null;
  selected.value = row?.id || '';
  await loadChildren();
}
const deleting = ref(null);
function askDelete() {
  mode.value = '';
  error.value = '';
  message.value = '';
  deleting.value.showModal();
}
function removeArt() {
  const { id, version, title } = parent.value;
  deleting.value.close();
  execute(async () => {
    await change('/artworks/' + id + '?expectedVersion=' + version, undefined, 'DELETE');
    const page = parentPage.value?.page || 1;
    selectedParent.value = null;
    selected.value = '';
    children.value = [];
    await showPage(parents.value.length === 1 && page > 1 ? page - 1 : page);
    message.value = '已删除《' + title + '》';
  });
}
async function refresh() {
  await loadParents(parentPage.value?.page || 1);
  if (!selected.value) selected.value = parents.value[0]?.id || '';
  selectedParent.value = selected.value ? await read((admin.value ? '/venues/' : '/artworks/') + selected.value) : null;
  await loadChildren(childPage.value?.page || 1);
}
async function selectParent(row) {
  selected.value = row.id; selectedParent.value = row; mode.value = '';
  await loadChildren();
}
onMounted(() => execute(refresh));
function begin(type, row) {
  mode.value = type;
  focusPanel();
  image.value = null;
  form.value = row
    ? { ...row }
    : admin.value
      ? type === 'parent'
        ? { city: '', planWidthMm: 8000, planHeightMm: 6000 }
        : { displayMethod: 'WALL', xMm: 0, yMm: 0, maxWidthMm: 800, maxHeightMm: 600 }
      : type === 'parent'
        ? { category: 'ILLUSTRATION', authorName: auth.user.displayName, publicConsent: false }
        : { displayMethod: 'WALL', widthMm: 300, heightMm: 400 };
}
function persist() {
  execute(async () => {
    const f = form.value;
    const editing = !!f.id;
    let body, path;
    if (mode.value === 'condition') {
      await change('/exhibits/' + f.id + '/condition-records', {
        expectedVersion: f.version,
        targetCondition: f.targetCondition,
        reason: f.reason,
      });
    } else {
      if (admin.value && mode.value === 'parent') {
        body = {
          name: f.name,
          city: f.city,
          address: f.address,
          description: f.description,
          planWidthMm: f.planWidthMm,
          planHeightMm: f.planHeightMm,
        };
        path = '/venues';
      } else if (admin.value) {
        body = {
          code: f.code,
          name: f.name,
          xMm: f.xMm,
          yMm: f.yMm,
          maxWidthMm: f.maxWidthMm,
          maxHeightMm: f.maxHeightMm,
          displayMethod: f.displayMethod,
        };
        path = editing ? '/slots' : '/venues/' + selected.value + '/slots';
      } else if (mode.value === 'parent') {
        body = {
          title: f.title,
          authorName: f.authorName,
          category: f.category,
          description: f.description,
          sourceUrl: f.sourceUrl || '',
          sourceCredit: f.sourceCredit || '',
        };
        if (image.value) {
          body.promoAttachmentId = await upload(image.value, 'ARTWORK_PROMO');
          body.publicConsent = !!f.publicConsent;
        }
        path = '/artworks';
      } else {
        body = {
          artworkId: selected.value,
          code: f.code,
          widthMm: f.widthMm,
          heightMm: f.heightMm,
          displayMethod: f.displayMethod,
          conditionNote: f.conditionNote,
        };
        path = '/exhibits';
      }
      if (editing) {
        body.expectedVersion = f.version;
        body.enabled = f.enabled;
      }
      const saved = await change(
        path + (editing ? '/' + f.id : ''),
        body,
        editing ? 'PATCH' : 'POST'
      );
      if (mode.value === 'parent') {
        selected.value = saved.id;
        if (!editing || !(saved.title || saved.name).includes(keyword.value.trim())) {
          keyword.value = '';
          parentPage.value = null;
        }
      }
    }
    mode.value = '';
    await refresh();
    message.value = '已保存';
    focusPanel();
  });
}
</script>
<template>
  <div class="desk-grid">
    <aside class="desk-index">
      <div class="desk-heading">
        <h2>{{ admin ? '场地目录' : '我的作品' }}</h2>
      </div>
      <form class="desk-search-form" @submit.prevent="execute(() => showPage(1))">
        <input v-model="keyword" :aria-label="admin ? '查找场地' : '查找作品'" placeholder="输入名称查找" maxlength="160" />
        <button :disabled="busy">查找</button>
      </form>
      <button
        v-for="p in parents"
        :key="p.id"
        class="index-row"
        :aria-current="String(p.id) === String(selected)"
        @click="
          execute(async () => {
            await selectParent(p); if (matchMedia('(max-width: 820px)').matches) focusPanel();
          })
        "
      >
        {{ p.name || p.title }}
        <span>↗</span>
      </button>
      <p v-if="!parents.length && !busy">{{ keyword ? '没有匹配记录，请修改关键词。' : '暂无记录，可在此新增。' }}</p>
      <PageControls :data="parentPage" :busy="busy" label="目录分页" @page="n => execute(() => showPage(n))" />
    </aside>
    <section class="desk-paper" ref="panel">
      <div class="cue-band" v-if="!admin && !mode && parent">
        <div><h3>{{childPage?.total ? '选择一场正在征集的展览' : '登记这件作品的实物'}}</h3>
        <p>{{childPage?.total ? '申请时按实物编号选择，提交后可在借展档案跟进。' : '登记实物编号、尺寸和展示方式后，才能申请参展。'}}</p></div>
        <RouterLink v-if="childPage?.total" class="print-btn" to="/studio?tab=shows&collect=1">去选展览 →</RouterLink>
        <button v-else class="print-btn" @click="begin('child')">登记实物 →</button>
      </div>
      <p v-if="!admin && !parent && !mode && !busy && !keyword">先点「新增作品」，填写作品名称与作者，再登记实物。</p>
      <div v-if="parent" class="desk-heading">
        <h2>{{ parent.name || parent.title }}</h2>
        <div class="inventory-actions">
          <button :disabled="busy" @click="begin('parent', parent)">编辑</button>
          <button v-if="!admin" class="remove-link" :disabled="busy" @click="askDelete">删除作品</button>
        </div>
      </div>
      <dialog ref="deleting" class="delete-art" aria-labelledby="delete-heading">
        <h3 id="delete-heading">删除《{{ parent?.title }}》？</h3>
        <p>删除后无法恢复。已关联实物或图片的作品会保留。</p>
        <div class="desk-buttons">
          <button autofocus class="btn small" @click="deleting.close()">取消</button>
          <button class="remove-link" :disabled="busy" @click="removeArt">确认删除</button>
        </div>
      </dialog>
      <p role="status" v-if="message" class="save-notice">{{ message }}</p>
      <p role="alert" v-if="error" class="remove-link">
        {{ error }}
        <button @click="execute(refresh)">刷新</button>
      </p>
      <p v-if="parent" class="desk-meta">
        {{ parent.address || parent.authorName }} · {{ parent.description || '暂无简介' }}
      </p>
      <p v-if="parent?.sourceCredit" class="source-credit">{{ parent.sourceCredit }}</p>
      <a v-if="parent?.sourceUrl?.startsWith('https://')" class="text-link" :href="parent.sourceUrl" target="_blank" rel="noopener noreferrer">查看作品来源（新窗口）</a>
      <div v-if="parent" class="desk-heading">
        <h3>{{ admin ? '固定展位' : '实体展品' }}</h3>
        <button @click="begin('child')">＋ 登记</button>
      </div>
      <div v-for="c in children" :key="c.id" class="desk-line">
        <div>
          <strong>{{ c.name || c.code }}</strong>
          <small>
            {{ c.maxWidthMm || c.widthMm }} × {{ c.maxHeightMm || c.heightMm }} mm ·
            {{ c.displayMethod === 'WALL' ? '墙面' : '画架' }}
          </small>
        </div>
        <div>
          <button @click="begin('child', c)">编辑</button>
          <button v-if="!admin" @click="begin('condition', c)">物况</button>
        </div>
      </div>
      <PageControls v-if="childPage" :data="childPage" :busy="busy" label="实物分页" @page="n => execute(() => loadChildren(n))" />
      <form v-if="mode" class="desk-form inventory-form" @submit.prevent="persist">
        <h3>
          {{
            mode === 'condition'
              ? '登记物况'
              : (form.id ? '编辑' : '新增') +
                (mode === 'parent' ? (admin ? '场地' : '作品') : admin ? '展位' : '实物')
          }}
        </h3>
        <template v-if="mode === 'condition'">
          <label>
            新物况
            <select v-model="form.targetCondition" required>
              <option value="NORMAL">正常</option>
              <option value="MAINTENANCE">维护中</option>
              <option value="RETIRED">退役</option>
            </select>
          </label>
          <label>
            原因
            <input v-model="form.reason" required />
          </label>
        </template>
        <template v-else-if="mode === 'parent' && admin">
          <label>
            场地名称
            <input v-model="form.name" required />
          </label>
          <label>
            城市
            <input v-model="form.city" required />
          </label>
          <label>
            地址
            <input v-model="form.address" required />
          </label>
          <label>
            场地宽（mm）
            <input type="number" min="1" v-model.number="form.planWidthMm" required />
          </label>
          <label>
            场地高（mm）
            <input type="number" min="1" v-model.number="form.planHeightMm" required />
          </label>
        </template>
        <template v-else-if="mode === 'parent'">
          <label>
            作品名
            <input v-model="form.title" required />
          </label>
          <label>
            作者
            <input v-model="form.authorName" required />
          </label>
          <label>
            类型
            <select v-model="form.category">
              <option value="ILLUSTRATION">插画</option>
              <option value="PHOTOGRAPHY">摄影</option>
              <option value="PAINTING">绘画</option>
            </select>
          </label>
          <label>
            来源链接（选填）
            <input v-model="form.sourceUrl" type="url" pattern="https://.*" maxlength="500" placeholder="https://… 馆藏或授权页面" />
          </label>
          <label>
            来源与署名（选填）
            <textarea v-model="form.sourceCredit" maxlength="500" placeholder="原作题名、年代、馆藏编号与图片许可；自己的作品可留空" />
          </label>
          <label>
            宣传图片
            <input
              type="file"
              accept="image/png,image/jpeg,image/webp"
              @change="image = $event.target.files[0]"
            />
          </label>
          <label v-if="image">
            <input type="checkbox" v-model="form.publicConsent" />
            授权公开展示此图
          </label>
        </template>
        <template v-else>
          <label>
            编号
            <input v-model="form.code" pattern="[a-zA-Z0-9_-]+" required />
          </label>
          <label>
            展示方式
            <select v-model="form.displayMethod">
              <option value="WALL">墙面</option>
              <option value="EASEL">画架</option>
            </select>
          </label>
          <template v-if="admin">
            <label>
              展位名称
              <input v-model="form.name" required />
            </label>
            <label
              v-for="[k, n] in [
                ['xMm', '横坐标'],
                ['yMm', '纵坐标'],
                ['maxWidthMm', '可用宽度'],
                ['maxHeightMm', '可用高度'],
              ]"
              :key="k"
            >
              {{ n }}（mm）
              <input type="number" min="0" v-model.number="form[k]" required />
            </label>
          </template>
          <template v-else>
            <label>
              宽（mm）
              <input type="number" min="1" v-model.number="form.widthMm" required />
            </label>
            <label>
              高（mm）
              <input type="number" min="1" v-model.number="form.heightMm" required />
            </label>
            <label>
              物况说明
              <input v-model="form.conditionNote" />
            </label>
          </template>
        </template>
        <label v-if="mode === 'parent'">
          简介
          <textarea v-model="form.description"></textarea>
        </label>
        <label v-if="form.id && mode !== 'condition'">
          <input type="checkbox" v-model="form.enabled" />
          启用
        </label>
        <div class="desk-buttons">
          <button class="btn small" :disabled="busy">保存</button>
          <button type="button" @click="mode = ''">收起</button>
        </div>
      </form>

    </section>
  </div>
</template>

<style scoped>
.inventory-actions { display:flex; gap:1rem; flex-shrink:0; flex-wrap:wrap; }
.delete-art { margin:auto; width:min(440px, 90vw); padding:30px; background:#fffaf1;
  color:#233d32; border:0; border-radius:14px; box-shadow: none; }
.delete-art::backdrop { background:#17272173; }
.delete-art h3 { font-size:1.35rem; overflow-wrap:anywhere; }
.delete-art p { line-height:1.65; margin:1.1rem 0 1.5rem; }
.delete-art .desk-buttons { display:flex; align-items:center; gap:22px; justify-content:flex-end; }
.remove-link, .inventory-actions .remove-link { color:#9e3e27; }
.save-notice { color:#265b3c; overflow-wrap:anywhere; padding-block:6px; }
</style>
