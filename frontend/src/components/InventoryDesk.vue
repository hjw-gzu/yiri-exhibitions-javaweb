<script setup>
import { ref, onMounted, computed } from 'vue';
import { auth } from '../api';
import { read, records, upload, change, useOperation } from '../studio';
const admin = computed(() => auth.user.role === 'ADMIN');
const parents = ref([]),
  children = ref([]),
  selected = ref(''),
  mode = ref(''),
  image = ref(null);
const { busy, error, message, execute } = useOperation();
const form = ref({});
const parent = computed(() => parents.value.find((v) => String(v.id) === String(selected.value)));
async function loadChildren() {
  children.value = !selected.value
    ? []
    : admin.value
      ? (await read('/venues/' + selected.value + '/slots')).map((x) => x.slot)
      : await records('/exhibits?artworkId=' + selected.value);
}
async function refresh() {
  parents.value = await records(admin.value ? '/venues' : '/artworks');
  if (!parents.value.some((x) => String(x.id) === String(selected.value)))
    selected.value = parents.value[0]?.id || '';
  await loadChildren();
}
onMounted(() => execute(refresh));
function begin(type, row) {
  mode.value = type;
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
      if (mode.value === 'parent') selected.value = saved.id;
    }
    mode.value = '';
    await refresh();
    message.value = '已保存';
  });
}
</script>
<template>
  <div class="desk-grid">
    <aside class="desk-index">
      <div class="desk-heading">
        <h2>{{ admin ? '场地目录' : '我的作品' }}</h2>
        <button @click="begin('parent')">＋ 新增</button>
      </div>
      <button
        v-for="p in parents"
        :key="p.id"
        class="index-row"
        :aria-current="String(p.id) === String(selected)"
        @click="
          execute(async () => {
            selected = p.id;
            mode = '';
            await loadChildren();
          })
        "
      >
        {{ p.name || p.title }}
        <span>↗</span>
      </button>
      <p v-if="!parents.length && !busy">暂无记录，可在此新增。</p>
    </aside>
    <section class="desk-paper">
      <div v-if="parent" class="desk-heading">
        <h2>{{ parent.name || parent.title }}</h2>
        <button @click="begin('parent', parent)">编辑</button>
      </div>
      <p v-if="parent" class="desk-meta">
        {{ parent.address || parent.authorName }} · {{ parent.description || '暂无简介' }}
      </p>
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
      <form v-if="mode" class="desk-form" @submit.prevent="persist">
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
            </select>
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
      <p role="alert" v-if="error">
        {{ error }}
        <button @click="execute(refresh)">刷新</button>
      </p>
      <p role="status" v-if="message">{{ message }}</p>
    </section>
  </div>
</template>
