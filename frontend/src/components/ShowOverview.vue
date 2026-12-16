<script setup>
import { computed, ref } from 'vue';
import { statuses } from '../api';
const props = defineProps({ show: Object, ready: Object, states: Object, operations: Object });
const expanded = ref(false);
const phases = ['DRAFT', 'COLLECTING', 'READY', 'ON_DISPLAY', 'DISMANTLING', 'ENDED'];
const phaseIndex = computed(() => phases.indexOf(props.show.status));
const visibleBlockers = computed(() => expanded.value ? props.ready?.blockers : props.ready?.blockers.slice(0, 4));
const preparation = computed(() => ['COLLECTING', 'READY'].includes(props.show.status));
const breakdown = computed(() => (props.states?.states || []).filter((s) => s.count > 0));
</script>
<template>
  <ol v-if="phaseIndex >= 0" class="show-stages" aria-label="展览阶段">
    <li v-for="(phase, i) in phases" :key="phase" :class="{ complete: i < phaseIndex, current: i === phaseIndex }" :aria-current="i === phaseIndex ? 'step' : undefined"><span class="phase-node" aria-hidden="true"></span><span>{{ statuses[phase] }}</span></li>
  </ol>
  <div class="show-analysis">
  <section v-if="operations" class="show-overview">
    <div class="section-rule">
      <h3>本展进度</h3>
      <span>当前身份可见范围</span>
    </div>
    <dl class="show-numbers">
      <div>
        <dt>借展总数</dt>
        <dd>{{ operations.total }}</dd>
      </div>
      <div>
        <dt>曾接收</dt>
        <dd>{{ operations.received }}</dd>
      </div>
      <div>
        <dt>已归还</dt>
        <dd>{{ operations.returned }}</dd>
      </div>
      <div>
        <dt>未结异常</dt>
        <dd>{{ operations.openIncidents }}</dd>
      </div>
    </dl>
    <details v-if="breakdown.length" open>
      <summary>借展状态分布 · {{ states.total }} 单</summary>
      <ul class="show-breakdown">
        <li v-for="s in breakdown" :key="s.status">
          <span>{{ statuses[s.status] || s.status }}</span>
          <meter v-reveal :value="s.count" :max="states.total"></meter>
          <b>{{ s.count }}</b>
        </li>
      </ul>
    </details>
  </section>
  <section v-if="ready && preparation" class="readiness-panel">
    <header class="section-rule">
      <h3>开幕准备</h3>
      <span :class="ready.ready ? 'ok-tone' : 'warn-tone'">
        {{ ready.ready ? '条件已满足' : ready.blockers.length + ' 项待办' }}
      </span>
    </header>
    <ul v-if="!ready.ready">
      <li v-for="b in visibleBlockers" :key="b.loanId + '-' + b.reason">
        <div>
          <strong>{{ b.title }}</strong>
          <span>{{ b.reason }}</span>
        </div>
        <RouterLink
          v-if="b.target === 'PLAN'"
          :to="{
            path: '/studio/exhibitions/' + show.id + '/plan',
            query: b.loanId ? { loan: b.loanId } : {},
          }"
        >
          查看布展图 ↗
        </RouterLink>
        <RouterLink v-else :to="'/loans/' + b.loanId">打开借展单 ↗</RouterLink>
      </li>
    </ul>
    <button v-if="ready.blockers.length > 4" class="task-expand" @click="expanded = !expanded">{{ expanded ? '收起待办' : '展开全部 ' + ready.blockers.length + ' 项待办' }}</button>
    <p v-if="ready.ready">本场参展实物已满足开幕检查。开展时将再次核对当前记录。</p>
  </section>
  </div>
</template>
