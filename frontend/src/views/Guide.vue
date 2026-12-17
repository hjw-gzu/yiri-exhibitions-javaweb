<script setup>
import { inject } from 'vue';
const askXiaoyi = inject('askXiaoyi');
import IllustratedAction from '../components/IllustratedAction.vue';
import { auth } from '../api';
const stepRoles = [['ADMIN'], ['PROVIDER'], ['CURATOR'], ['PROVIDER','CURATOR'], ['CURATOR','STAFF'], ['CURATOR','STAFF'], ['CURATOR','STAFF','PROVIDER']];
const steps = [
  { role: '管理员', title: '准备一处可以布展的空间', text: '进入「场地管理 → 合作场地」，新增场地名称、地址和空间尺寸，再登记固定展位的位置、尺寸与墙面 / 画架方式。', result: '场地和展位保存后，可在创建展览及二维布展中选择。', to: '/studio?tab=inventory', action: '进入场地管理' },
  { role: '作品提供者', title: '录入作品，再登记每一件实物', text: '在「作品与实物」录入题名、作者、类别和简介，上传自己的宣传图片。使用开放馆藏图片时填写来源和署名。每一件参展实物单独登记编号、尺寸、展示方式和物况。', result: '作品内容与实物分开保存。同一作品可以有多份实物，每份单独预约和归还。', to: '/studio?tab=inventory', action: '进入作品管理' },
  { role: '策展人', title: '创建展览，开放征集', text: '从「我要策展」进入策展室，点「新建展览」。定主题、选场地、排展期，预览后保存草稿。补齐封面、安排现场成员，确认开放征集后可下载邀请函。', result: '展览由草稿进入筹备阶段，作品提供者可以查看征集并申请参加。', to: '/studio?tab=shows', action: '进入策展室' },
  { role: '提供者 → 策展人', title: '申请借展，确认档期', text: '提供者在目标展览选择自己的实物并提交申请。策展人打开借展单，核对信息后批准。重复申请、冲突档期及无权限操作会被拒绝。', result: '借展单从待确认进入已批准，系统同时预留实物档期。', to: '/workspace?tab=loans', action: '查看借展单' },
  { role: '策展人 / 现场人员', title: '接收实物，安排展位并安装', text: '实际收到展品后，在借展单登记「入场接收」，上传当时的物况照片。策展人在二维布展中选择展品与固定展位、保存方案；现场人员完成安装后登记「确认安装」。', result: '排期与实际安装分别记录。尺寸或展示方式不匹配时，需要重新选择展位。', to: '/studio?tab=shows', action: '查看布展与开幕准备' },
  { role: '策展人 / 现场人员', title: '核对开幕准备，正式开展', text: '查看展览执行页的待办，处理未批准、未接收、未安装或未结异常。条件满足后，策展人依次选择「标记就绪」「正式开展」。展出期间继续记录保管交接与物况。', result: '展览和相关借展单按业务规则同步进入展出阶段，每次状态变化保留处理人、时间和备注。', to: '/studio?tab=shows', action: '检查展览进度' },
  { role: '策展人 → 现场人员 → 提供者', title: '撤展、归还，逐件核对签收', text: '策展人开始撤展，现场人员逐件确认撤下。展位全部腾空后，策展人可以结束现场展览。登记归还交接后，提供者打开借展单核对入场与归还记录，再确认收件。展览结束后，超期未签收的实物仍可从工作台的「归还跟进」找到。', result: '提供者签收后，这一件实物的借展状态变为已归还。打开交接记录可查双方经手人和签收时间，也可打印核对单。', to: '/workspace?tab=loans', action: '核对归还记录' },
];
</script>
<template>
  <div class="guide-page shell">
    <RouterLink class="back-link" to="/workspace">返回我的工作台</RouterLink>
    <header class="guide-heading">
      <div><h1>完成一次策展</h1><p>从空间、作品到安心归还，按顺序完成这七步。</p><p class="guide-intro">这里的表单会写入真实数据库，图片会保存为文件。搬运、安装和检查在现场完成，再由对应人员如实登记。</p><button class="work-ask guide-ask" @click="askXiaoyi()">有问题？问小一 ↗</button></div>
      <div class="guide-plates" aria-hidden="true">
        <img class="guide-plate-binding" src="/art/editorial/bamboo-album.webp" alt="" width="430" height="655" />
        <img class="guide-plate-birds" src="/art/editorial/flowers-and-birds.webp" alt="" width="690" height="694" />
      </div>
    </header>
    <section class="guide-preparation" aria-labelledby="prepare-title">
      <h2 id="prepare-title">开始前，准备这些资料</h2>
      <p>一处场地与展位尺寸、至少一件作品及实物、宣传图、展览日期，以及入场 / 归还时拍摄的物况照片。公开注册默认是作品提供者；策展人和现场人员由管理员分配角色。各步骤由对应身份登录操作。</p>
      <p>首次在本机打开，已有初始化案例可供熟悉操作。创建自己的展览时，直接通过页面录入即可，不必重新导入数据库。当前支持逐条录入和图片上传，尚无 Excel 批量导入。</p>
    </section>
    <ol class="guide-steps">
      <li v-for="(step, index) in steps" :key="step.title">
        <span class="guide-step-number" aria-hidden="true">{{ index + 1 }}</span>
        <div><h2>{{ step.title }}</h2><span class="guide-role">{{ step.role }}</span><p>{{ step.text }}</p><p class="guide-result"><strong>完成标志：</strong>{{ step.result }}</p><RouterLink v-if="!auth.user || stepRoles[index].includes(auth.user.role)" class="text-link" :to="step.to">{{ step.action }} →</RouterLink><p v-else class="guide-role">此步需由 {{ step.role }} 登录操作。</p></div>
      </li>
    </ol>
    <section class="guide-exception">
      <h2>如果出现损伤或缺件</h2><p>现场人员报告异常并上传照片，认领处理后提交处置方案。物主可以认可，也可以说明原因退回；处理人修订后再次提交。异常结案后，再按实际物况完成归还。管理员不能代替物主签收。</p>
      <p>操作入口随角色和当前状态变化。看到冲突提示时，先重新读取记录；不要反复提交同一个动作。</p>
    </section>
    <IllustratedAction to="/workspace" image="/art/editorial/landscape.webp" label="从我的工作台开始" description="按当前身份处理展览、作品与借展单" />
  </div>
</template>
