<script setup>
import { computed, onBeforeUnmount, ref, nextTick } from 'vue';
import { dateIssue, schedule } from '../curation';
import { chinaDate } from '../studio';
import { mediaUrl } from '../api';
import RemoteSelect from './RemoteSelect.vue';

const props = defineProps({original:Object, locked:Boolean, busy:Boolean, error:String});
const emit = defineEmits(['save','close']);
const data = ref(props.original ? {...props.original} : {title:'',venueId:'',introduction:'',...schedule(chinaDate(),1)});
const step = ref(0), picture=ref(null), preview=ref(''), field=ref(null), area=ref(null), venue=ref(null);
const warnings=ref(''), venueName=ref(props.original?.venueName || '');
const steps=['定主题','排展期','看预览'];
const dates=[['entryDate','入场'],['openingDate','开幕'],['closingDate','闭展'],['returnDueDate','归还期限']];
const background = computed(()=>preview.value || mediaUrl(data.value.coverUrl));
const issue = computed(()=>dateIssue(data.value));
function choose(e){
  const file=e.target.files[0];
  if(preview.value) URL.revokeObjectURL(preview.value);
  preview.value=''; picture.value=file;
  if(file) preview.value=URL.createObjectURL(file);
}
onBeforeUnmount(()=>{if(preview.value) URL.revokeObjectURL(preview.value)});
function applyDays(n) {
  Object.assign(data.value,schedule(data.value.entryDate || chinaDate(), n));
}
async function go(n) {
  step.value=n;
  warnings.value='';
  await nextTick();
  area.value.focus({preventScroll:true});
  area.value.scrollIntoView({block:'start'});
}
function advance() {
  if(props.busy) return;
  if(step.value===0) {
    if (!data.value.title.trim()) {warnings.value='给展览取个名字，再选择场地。';field.value.focus();return}
    if (!data.value.venueId) {warnings.value='请选择启用的场地。没有可用场地时，请联系管理员登记。';return}
    if(!props.locked) venueName.value=venue.value?.querySelector('select')?.selectedOptions[0]?.textContent || data.value.venueName;
  }
  if(step.value===1 && issue.value) return;
  if(step.value<2) return go(step.value+1);
  emit('save',{...data.value,title:data.value.title.trim()},picture.value);
}
</script>
<template>
  <form ref="area" tabindex="-1" class="curate-form" @submit.prevent="advance">
    <header><h2>{{ original ? '编辑展览' : '创建展览' }}</h2><button type="button" class="quiet-btn" :disabled="busy" @click="emit('close')">取消编辑</button></header>
    <ol class="route-line" aria-label="创建步骤">
      <li v-for="(label,i) in steps" :key="label" :aria-current="step===i?'step':undefined" :class="{done:i<step}"><b>0{{i+1}}</b>{{label}}</li>
    </ol>
    <section v-show="step===0" class="draft-setup">
      <div class="curate-fields">
        <label>展览主题<input ref="field" v-model="data.title" placeholder="例如，城市的第一场雨" maxlength="160" /></label>
        <div ref="venue">
          <p v-if="locked">场地 · {{ data.venueName }}（已有申请，场地和展期已锁定）</p>
          <RemoteSelect v-else v-model="data.venueId" path="/venues?enabled=true" label="场地" :initial-label="data.venueName" />
        </div>
        <label>展览介绍 <small>选填</small><textarea v-model="data.introduction" rows="3" maxlength="4000" placeholder="想让观众在这里看见什么？"></textarea></label>
      </div>
      <div class="draft-picture">
        <label class="cover-file">
          <img v-if="background" :src="background" alt="封面预览"/>
          <span v-else class="blank-cover"><svg viewBox="0 0 56 46" width="56" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2.5"><rect x="3" y="3" width="50" height="40" rx="3"/><circle cx="18" cy="15" r="4"/><path d="m4 37 14-12 8 6 12-13 14 15"/></svg>添加展览封面</span>
          <span class="file-cta">{{background?'更换封面':'选择图片'}}</span>
          <input type="file" aria-label="公开封面" accept="image/png,image/jpeg,image/webp" @change="choose" />
        </label>
        <p>{{original && !background?'未选择文件时保留原有封面。草稿封面将在开放征集后公开。':'支持 JPG、PNG、WebP。可先存草稿，开放征集前请补好封面。'}}</p>
      </div>
    </section>
    <section v-if="step===1" class="dates-pane">
      <h3>从入场到归还</h3>
      <p>{{ locked ? '已收到借展申请，场地和展期已锁定。' : '选好入场日，再按展期快速填入日期。可以逐项微调。' }}</p>
      <div v-if="!locked" class="quick-dates">
        <button type="button" v-for="[n,label] in [[1,'一日展'],[3,'三日展'],[7,'一周展']]" :key="n" @click="applyDays(n)">{{label}}</button>
      </div>
      <div class="curate-fields days"><label v-for="[key,label] of dates" :key="key">{{label}}<input type="date" v-model="data[key]" :disabled="locked" /></label></div>
      <p v-if="issue" role="alert">{{issue}}</p>
    </section>
    <section v-if="step===2">
      <div class="paper-preview">
        <img v-if="background" :src="background" alt="展览封面"/><div v-else class="blank-cover">{{original?'不更换原有封面':'封面待补'}}</div>
        <div><h3>{{ data.title }}</h3><p>{{venueName}}</p><strong>{{data.openingDate}} 至 {{data.closingDate}}</strong><p>入场 {{data.entryDate}}　归还 {{data.returnDueDate}}</p><p v-if="data.introduction">{{data.introduction}}</p></div>
      </div>
      <p class="preview-note">{{original?'仅更新展览资料，保留当前阶段。':'保存后进入草稿。安排现场成员并确认开放征集后，其他人才能申请参展。'}}</p>
    </section>
    <p v-if="warnings || error" role="alert">{{ warnings || error }}</p>
    <footer class="form-controls">
      <button v-if="step" type="button" :disabled="busy" class="quiet-btn" @click="go(step-1)">上一步</button>
      <button class="print-btn" type="submit" :disabled="busy || (step===1 && !!issue)">{{busy?'正在保存…':['下一步，排展期','预览展览',original?'保存修改':'保存草稿'][step]}} <span v-if="step!==2" aria-hidden="true">→</span></button>
    </footer>
  </form>
</template>
