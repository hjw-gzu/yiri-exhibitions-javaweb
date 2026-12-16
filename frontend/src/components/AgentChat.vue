<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import { auth, mediaUrl, request } from '../api';
import { calendar, itemKey, pathOf, useCollection } from '../visitCollection';

const emit = defineEmits(['close','reading','draft']);
const route = useRoute();
const {list,ephemeral,has,add,remove,move,exportList} = useCollection();
const map=ref(null), box=ref(null), scroll=ref(null), text=ref(''), err=ref(''), busy=ref(false);
const local=ref(false), shelf=ref(false), tree=ref(false), nodes=ref([]), current=ref(null);
const compare=ref(null), shows=ref([]), notice=ref(''), branch=ref(false), pending=ref('');
const active=computed(()=>nodes.value.find(n=>n.key===current.value));
const paired=computed(()=>nodes.value.find(n=>n.key===compare.value));
const panels=computed(()=>[paired.value, active.value].filter(Boolean));
const pageShow=computed(()=>/^\/exhibitions\/\d+$/.test(route.path)?route.params.id:null);
const pageLoan=computed(()=>route.path.startsWith('/loans/')?route.params.id:null);
const welcome=computed(()=>pageLoan.value?'这笔借展，下一步呢？':pageShow.value?'这场展，怎么看？':'今天想看点什么？');
const questions=computed(()=>{
  const a=active.value;
  if(a?.loan || (!a && pageLoan.value))return ['查这笔借展的下一步','异常退回后怎么办？','我的借展统计'];
  if(a?.show || (!a && pageShow.value))return ['为这场展安排15分钟路线','这场展有哪些作品？','推荐其他展览'];
  return ['帮我找花鸟展','怎么申请借展？',auth.user?'我的借展进度':'贵阳有哪些展览？'];
});
let seq=0, controller, flashTimer;
function ancestors(n){
  const path=[];
  for(let p=n;p;p=nodes.value.find(item=>item.key===p.parent))path.unshift(p);
  return path;
}
function focusBox() { if(!shelf.value && !tree.value) box.value?.focus({preventScroll:true}); }
function revealStep(){
  const el=map.value?.querySelector('.yi-node[aria-current]');
  if(!el || !map.value.clientHeight)return;
  const node=el.getBoundingClientRect(), box=map.value.getBoundingClientRect();
  if(node.bottom > box.bottom || node.top < box.top){
    map.value.scrollTop += node.bottom - box.bottom + 14;
  }
}
function resetScroll(){
  nextTick(()=>{if(scroll.value)scroll.value.scrollTop=0;revealStep();});
}
watch(tree,open=>{if(open)nextTick(revealStep);});
function flash(msg){notice.value=msg;clearTimeout(flashTimer);flashTimer=setTimeout(()=>notice.value='',3200);}
function display(key){
  if(busy.value)return;
  current.value=key;compare.value=null;tree.value=false;shelf.value=false;branch.value=false;
  err.value='';text.value='';resetScroll();nextTick(focusBox);
}
function fresh(){display(null);}
function erase(){if(busy.value)return; nodes.value=[];fresh();}
function swapShelf(){shelf.value=!shelf.value;tree.value=false;resetScroll();}
function pin(c){
 if(has(c)){remove(c);flash('已从看展夹移除');}
 else{add([c]);flash(has(c)?'已收进看展夹':'看展夹已满，最多保存 40 项');}
}
function addRoute(items){
 const before=list.value.length; add(items);
 flash(items.some(c=>!has(c))?'看展夹最多 40 项，部分作品未能收进。':'本次收进 '+(list.value.length-before)+' 件作品，已收藏的保留原顺序。');
}
function toggleCompare(n) {
  compare.value=compare.value===n.key?null:n.key;
  tree.value=false;shelf.value=false;resetScroll();
}
function follow(q, show, loan, parent=active.value){
  text.value=q;send({show,loan,parent});
}
function dive(c,n){
  if(c.kind==='show')follow('《'+c.title+'》这场展有哪些作品？',c.showId,null,n);
  else if(c.kind==='art')follow('请介绍《'+c.title+'》的图录资料。',c.showId,null,n);
  else if(c.kind==='loan')follow('这笔借展的进度和下一步是什么？',null,c.id,n);
}
function segments(n) {
  return n.answer.split(/(《[^《》]{1,140}》)/g).map(part=>({
    part, card:n.cards.find(c=>['show','art'].includes(c.kind)&&'《'+c.title+'》'===part)
  }));
}
function askTerm(event,n){
  const chosen=window.getSelection()?.toString().trim();
  if(chosen&&chosen.length<=45&&event.currentTarget.contains(window.getSelection()?.anchorNode)){
    current.value=n.key;compare.value=null;text.value='能再讲讲「'+chosen+'」吗？';branch.value=true;nextTick(focusBox);
  }
}
function chooseBranch(n) {
  display(n.key);branch.value=true;nextTick(focusBox);
}
function stop(){
  controller?.abort();controller=null;
  if(pending.value&&!text.value)text.value=pending.value;
  pending.value='';busy.value=false;emit('reading',false);
}
async function start(prompt=''){
  if(prompt || (pageShow.value && active.value && String(active.value.show)!==String(pageShow.value)) ||
    (pageLoan.value && active.value && String(active.value.loan)!==String(pageLoan.value))){
    fresh();text.value=prompt;
  }
  tree.value=false;
  if(!nodes.value.length && !shows.value.length){
    request('/public/exhibitions?pageSize=6').then(data=>shows.value=data.records.filter(s=>s.coverUrl).slice(0,3)).catch(()=>{});
  }
  if(matchMedia('(min-width: 760px)').matches || prompt)nextTick(focusBox);
}
defineExpose({start,stop,focusBox});
watch(()=>[auth.user?.id,auth.user?.role,auth.token],()=>{stop();erase();notice.value='';});
onBeforeUnmount(()=>{stop();clearTimeout(flashTimer);});
async function send(options={}){
  const question=text.value.trim();
  if(!question||busy.value)return;
  if(nodes.value.length>=60){err.value='已保留 60 条问题，请清空对话后继续。看展夹会保留。';return;}
  const parent=options.parent || active.value;
  const show=options.show!==undefined?options.show:(parent?parent.show:pageShow.value);
  const loan=options.loan!==undefined?options.loan:(parent?parent.loan:pageLoan.value);
  const ticket=controller=new AbortController();
  const member=!!auth.token;
  const trail=ancestors(parent).slice(-4).map(n=>n.question);
  tree.value=false;shelf.value=false;busy.value=true;emit('reading',true);
  pending.value=question;err.value='';text.value='';resetScroll();
  try{
   const result=await request(member?'/agent/ask':'/public/agent/ask',{
    authenticated:member,method:'POST',timeoutMs:45000,signal:ticket.signal,
    body:{question,trail,exhibitionId:show||null,loanId:member&&loan?loan:null,
      visibleTitles:parent?.cards.filter(c=>['show','art'].includes(c.kind)).slice(0,10).map(c=>c.title.slice(0,140)) || [],
      localOnly:local.value}
   });
   if(ticket.signal.aborted)return;
   const ids=[...new Set(result.cards.map(c=>c.showId).filter(Boolean))];
   const loans=result.cards.filter(c=>c.kind==='loan');
   const key=++seq;
   const node={key,question,parent:parent?.key,depth:parent?parent.depth+1:0,
     show:ids.length===1?ids[0]:null,loan:loans.length===1?loans[0].id:null,
     kind:branch.value?'分支':parent?'追问':'起点',...result};
   nodes.value.push(node);current.value=key;
   compare.value=branch.value?parent?.key:null;
   branch.value=false;resetScroll();
  }catch(e){
   if(!ticket.signal.aborted){text.value=question;err.value=e.message;}
  }finally{
   if(controller===ticket){controller=null;busy.value=false;pending.value='';emit('reading',false);
     if(matchMedia('(min-width: 760px)').matches)nextTick(focusBox);}
  }
}
</script>

<template>
  <div class="yi">
    <div class="yi-bar">
      <button type="button" class="yi-tree-btn" :disabled="busy" @click="tree=!tree;shelf=false" :aria-pressed="tree">分支 {{ nodes.length }}</button>
      <button type="button" @click="fresh" :disabled="busy">＋ 新话题</button>
      <button type="button" class="yi-open-shelf" :aria-pressed="shelf" @click="swapShelf" :disabled="busy">
        <svg width="17" height="18" viewBox="0 0 18 20" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M3 2h12v16L9 14l-6 4Z"/></svg>
        看展夹 {{ list.length }}
      </button>
    </div>
    <aside ref="map" class="yi-map" :class="{ 'mobile-tree':tree }" aria-label="对话分支">
      <div class="yi-map-title"><strong>对话分支</strong><button v-if="nodes.length" :disabled="busy" @click="erase">清空对话</button></div>
      <template v-if="!nodes.length">
        <div class="yi-index">
          <span class="yi-index-number">01</span>
          <strong>从一个问题开始</strong>
          <span class="yi-index-number">02</span>
          <strong>点展名，展开作品</strong>
          <span class="yi-index-number">03</span>
          <strong>选中回答里的词继续问</strong>
        </div>
        <p>换个方向时，回到任一问题就能再开一条分支。</p>
      </template>
      <div class="yi-tree" v-else>
        <div v-for="n in nodes" :key="n.key" class="yi-twig" :style="{'--depth':Math.min(3,n.depth)}">
          <button class="yi-node" :aria-current="n.key===current?'step':undefined" @click="display(n.key)" :disabled="busy">
            <small>{{ String(n.key).padStart(2,'0') }} {{ n.parent?'↳ '+n.parent+' / ':'' }}{{ n.kind }}</small>
            <span>{{ n.question }}</span>
          </button>
          <button v-if="active&&n.key!==current" class="yi-pair" @click="toggleCompare(n)" :disabled="busy" :aria-pressed="compare===n.key">{{ compare===n.key?'取消对照':'并排对照' }}</button>
        </div>
      </div>
    </aside>
    <section class="yi-main" :class="{ 'hide-mobile':tree }">
      <div ref="scroll" class="yi-scroll" tabindex="0" aria-label="小一回答与资料">
        <div v-if="shelf" class="yi-collection">
          <div class="yi-heading"><h3>我的看展夹</h3><button v-if="list.length" class="yi-press" @click="exportList">导出路线 ↓</button></div>
          <p>{{ ephemeral?'浏览器未允许保存，本次关闭页面后清空。':'仅保存在当前浏览器。按你想看的顺序排列。' }}</p>
          <div v-if="!list.length" class="yi-empty"><strong>还没有收进来的展览或作品</strong><button class="yi-press" @click="swapShelf">回去挑几件 ↗</button></div>
          <div v-for="(c,i) in list" :key="itemKey(c)" class="yi-saved">
            <b>{{ String(i+1).padStart(2,'0') }}</b>
            <img v-if="mediaUrl(c.image)" :src="mediaUrl(c.image)" alt="">
            <div><RouterLink :to="pathOf(c)" @click="emit('close')">{{ c.title }} ↗</RouterLink><small>{{ c.detail }}</small></div>
            <div class="yi-order"><button :disabled="!i" :aria-label="'上移'+c.title" @click="move(i,-1)">↑</button>
              <button :disabled="i===list.length-1" :aria-label="'下移'+c.title" @click="move(i,1)">↓</button>
              <button @click="remove(c)">移除</button></div>
          </div>
        </div>
        <div v-else-if="busy" class="yi-wait" role="status"><span class="yi-kicker">你的问题</span><h3>{{ pending }}</h3>
          <div class="yi-progress"><i></i></div>小一正在查找资料… <button @click="stop">停止</button></div>
        <div v-else-if="!active" class="yi-welcome">
          <div class="yi-heading"><h3>{{ welcome }}</h3></div>
          <p>可以直接问我，也可以从一场展览开始。</p>
          <div v-if="shows.length" class="yi-prints">
            <button v-for="(s,i) in shows" :key="s.id" @click="dive({kind:'show',title:s.title,showId:s.id})">
              <img :src="mediaUrl(s.coverUrl)" :alt="s.title" />
              <span>{{ s.title.split(' · ')[0] }} ↗</span>
              <small>{{ s.openingDate?.slice(5).replace('-',' / ') }}</small>
            </button>
          </div>
          <p v-else class="yi-empty">试着问我「如何完成一次借展？」</p>
        </div>
        <div v-else class="yi-answers" :class="{duet:!!paired}">
          <article class="yi-answer" v-for="n in panels" :key="n.key">
            <div class="yi-heading">
              <small class="yi-kicker">{{ String(n.key).padStart(2,'0') }} / {{ n.kind }}</small>
              <button v-if="paired&&n.key!==active.key" @click="compare=null">退出对照 ×</button>
              <button v-if="!paired&&n.parent" @click="display(n.parent)">← 上一问</button>
            </div>
            <h3>{{ n.question }}</h3>
            <p class="yi-text" aria-live="polite" @mouseup="askTerm($event,n)"><template v-for="(seg,i) in segments(n)" :key="i"><button v-if="seg.card" type="button" class="yi-term" @click="dive(seg.card,n)">{{ seg.part }}</button><template v-else>{{ seg.part }}</template></template></p>
            <div class="yi-trace"><b>{{ n.mode==='agent'?'Agent · '+n.model:'本地查询' }}</b>
              <span v-for="(s,i) in n.steps" :key="i">{{ s.label }}{{ s.count?' × '+s.count:'' }}</span>
            </div>
            <div class="yi-related">
              <button @click="chooseBranch(n)">↳ 从这里分支</button>
              <button v-if="n.parent&&!paired" @click="compare=n.parent">和上一问对照</button>
              <button v-if="n.cards.filter(c=>c.kind==='art').length>1" @click="addRoute(n.cards.filter(c=>c.kind==='art'))">{{ n.steps.some(s=>s.tool==='visit_route')?'收下整条路线 ＋':'全部收进看展夹 ＋' }}</button>
            </div>
            <div class="yi-record" v-for="c in n.cards" :key="itemKey(c)">
              <img v-if="mediaUrl(c.image)" :src="mediaUrl(c.image)" alt="" loading="lazy"/>
              <div class="yi-data">
                <button v-if="['show','art','loan'].includes(c.kind)" class="yi-title" @click="dive(c,n)">{{ c.title }} <span>↳</span></button>
                <strong v-else>{{ c.title }}</strong>
                <small>{{ c.detail }}</small><small v-if="c.fromDate">{{ c.fromDate }} — {{ c.toDate }}</small>
                <div class="yi-tools">
                  <button v-if="c.kind==='draft'" @click="emit('draft')">去起草 ↗</button>
                  <RouterLink v-else :to="pathOf(c)" @click="emit('close')">打开{{ ({show:'展览',art:'作品',loan:'单据',login:'登录',desk:'工作台',guide:'指南'})[c.kind] }} ↗</RouterLink>
                  <button v-if="['show','art'].includes(c.kind)" :aria-pressed="has(c)" @click="pin(c)">{{ has(c)?'已收进看展夹 ✓':'收进看展夹 ＋' }}</button>
                  <button v-if="c.kind==='show'&&c.fromDate" @click="calendar(c)">存入日历 ↓</button>
                </div>
              </div>
            </div>
          </article>
        </div>
      </div>
      <div role="status" v-if="notice" class="yi-notice">{{ notice }}</div>
      <form v-show="!shelf" class="yi-compose" @submit.prevent="send()">
        <p v-if="err" role="alert" class="yi-error">{{ err }}</p>
        <div class="yi-chips">
          <button v-for="q in questions" :key="q" type="button" :disabled="busy" @click="follow(q)">{{ q }}</button>
        </div>
        <div class="yi-input"><textarea ref="box" aria-label="问小一" rows="2" maxlength="500" v-model="text"
          :placeholder="branch?'从第 '+active?.key+' 问另开一个分支…':active?'接着问，或切换对话分支…':'例如，帮我安排一条 15 分钟的花鸟看展路线'"
          @keydown.enter.exact="e=>{if(!e.isComposing && e.keyCode!==229){e.preventDefault();send()}}" :disabled="busy"></textarea>
          <button class="yi-press" :disabled="busy||!text.trim()">发送 <span>↗</span></button>
        </div>
        <div class="yi-privacy"><label><input type="checkbox" v-model="local" :disabled="busy">仅查本地</label>
          <span>{{ local?'只用平台数据，支持常用查询。':'模型会收到提问、最近 4 问和公开图录，请勿填写隐私。' }}</span>
        </div>
      </form>
    </section>
  </div>
</template>
