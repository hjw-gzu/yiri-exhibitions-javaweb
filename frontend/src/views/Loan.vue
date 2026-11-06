<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import { request, statuses, dateLabel } from '../api';
import AsyncState from '../components/AsyncState.vue';
import PhotoCompare from '../components/PhotoCompare.vue';
import LoanOperations from '../components/LoanOperations.vue';

const route = useRoute();
const loan = ref(null);
const loading = ref(true);
const error = ref('');
let controller;
const conditionLabels = { NORMAL: '正常', MAINTENANCE: '待维护', RETIRED: '已退役' };
const isException = computed(() => loan.value?.status === 'EXCEPTION');

async function load() {
  controller?.abort();
  controller = new AbortController();
  const current = controller;
  loading.value = true;
  error.value = '';
  loan.value = null;
  try {
    // Detail access is checked by the backend for this exact loan, not inferred from its ID.
    loan.value = await request('/loans/' + route.params.id, {
      authenticated: true,
      signal: current.signal,
    });
  } catch (failure) {
    if (failure.name !== 'AbortError') {
      error.value =
        failure.status === 404
          ? '没有找到你可以访问的这份借展记录。请返回列表查看当前可见记录。'
          : failure.status === 403
            ? '当前账号无权查看这份记录。请使用与你的实际职责相符的账号。'
            : failure.message;
    }
  } finally {
    if (current === controller) loading.value = false;
  }
}
watch(() => route.params.id, load, { immediate: true });
onBeforeUnmount(() => controller?.abort());
</script>

<template>
  <section class="loan-page shell">
    <RouterLink class="back-link" to="/workspace?tab=loans">← 返回借展记录</RouterLink>
    <AsyncState
      :loading="loading"
      :error="error"
      :empty="!loan"
      empty-title="暂时没有记录内容"
      empty-text="可以返回借展列表重新打开。"
      @retry="load"
    >
      <template v-if="loan">
        <div class="loan-heading">
          <div>
            <p class="eyebrow">OBJECT RECORD / 实物借展档案</p>
            <h1>{{ loan.artworkTitle }}</h1>
            <p class="loan-number">{{ loan.orderNo }}</p>
          </div>
          <span class="status" :data-status="loan.status">
            {{ statuses[loan.status] || loan.status }}
          </span>
        </div>

        <div class="loan-record-grid">
          <div class="loan-primary">
            <section class="loan-exhibition">
              <p class="eyebrow">PART OF THE EXHIBITION</p>
              <h2>{{ loan.exhibitionTitle }}</h2>
              <p>每件实物都有自己的编号，每次借展都有清楚的记录。</p>
              <div class="loan-date-pair">
                <div>
                  <span>约定入场日</span>
                  <strong>{{ dateLabel(loan.entryDate) }}</strong>
                </div>
                <span class="date-connector" aria-hidden="true">→</span>
                <div>
                  <span>归还期限</span>
                  <strong>{{ dateLabel(loan.returnDueDate) }}</strong>
                </div>
              </div>
            </section>

            <section class="loan-facts-section">
              <div class="subheading">
                <h2>实物与现场</h2>
                <span class="micro-label">当前记录</span>
              </div>
              <dl class="loan-facts">
                <div>
                  <dt>实物编号</dt>
                  <dd>{{ loan.exhibitCode }}</dd>
                </div>
                <div>
                  <dt>作品提供者</dt>
                  <dd>{{ loan.providerName }}</dd>
                </div>
                <div>
                  <dt>当前物况</dt>
                  <dd>{{ conditionLabels[loan.conditionStatus] || '尚未登记' }}</dd>
                </div>
                <div>
                  <dt>接收保管人</dt>
                  <dd>{{ loan.custodianName || '尚未登记接收保管人' }}</dd>
                </div>
                <div>
                  <dt>安装展位记录</dt>
                  <dd>{{ loan.slotName || '暂无安装展位记录' }}</dd>
                </div>
                <div>
                  <dt>实际安装</dt>
                  <dd>{{ loan.isInstalled ? '当前已安装' : '当前未安装' }}</dd>
                </div>
              </dl>
              <p class="module-footnote">
                此处显示安装记录中的位置，不能据此判断策展方案是否已安排展位。
              </p>
            </section>

            <PhotoCompare :loan="loan" />
            <LoanOperations :loan="loan" @updated="load" />
            <section class="loan-note">
              <p class="eyebrow">APPLICATION NOTE</p>
              <h2>申请备注</h2>
              <p :class="{ 'empty-note': !loan.applicationNote }">
                {{ loan.applicationNote || '这份借展申请未填写备注。' }}
              </p>
            </section>
          </div>

          <aside class="loan-side">
            <div class="loan-status-panel" :class="{ 'attention-panel': isException }">
              <span class="record-mark" aria-hidden="true">{{ isException ? '!' : '↔' }}</span>
              <p class="eyebrow">CURRENT STATUS</p>
              <h2>{{ statuses[loan.status] || loan.status }}</h2>
              <p>
                {{
                  isException
                    ? '这份借展正在处理异常。请以负责人员与作品提供者确认的处置结果为准。'
                    : '当前状态与现场信息来自这份借展记录，可返回列表继续查看其他实物。'
                }}
              </p>
            </div>
            <div class="record-boundary">
              <h3>关于这份档案</h3>
              <p>交接操作会记入时间线。撤下实物后，由现场人员登记归还，物主确认收件。</p>
            </div>
          </aside>
        </div>
      </template>
    </AsyncState>
  </section>
</template>
