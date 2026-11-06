'use strict';

// All records below are fictional, in-memory prototype data. No API or storage is used.
const works = [
  { id: 'bus', title: '末班车', code: 'EX-2026-001', owner: '周野', width: 600, height: 800, state: 'RECEIVED', number: '01' },
  { id: 'stairs', title: '楼梯的灯', code: 'EX-2026-002', owner: '许可', width: 900, height: 600, state: 'RECEIVED', number: '02' },
  { id: 'window', title: '还亮着的窗', code: 'EX-2026-003', owner: '沈禾', width: 500, height: 700, state: 'INSTALLED', number: '03' },
  { id: 'crossing', title: '凌晨交叉口', code: 'EX-2026-004', owner: '周野', width: 1100, height: 800, state: 'RECEIVED', number: '04' }
];
const slots = {
  A01: { width: 1200, height: 900, name: '临街墙面 / 左' },
  A02: { width: 700, height: 900, name: '临街墙面 / 右' },
  B01: { width: 600, height: 750, name: '阅读墙面 / 左' },
  B02: { width: 900, height: 700, name: '阅读墙面 / 右' }
};
const initialLayout = Object.freeze({ B01: 'window' });
let layout = { ...initialLayout };
let savedLayout = { ...initialLayout };
let selected = 'bus';
let layoutVersion = 1;
let toastTimer;

function cityArt(kind) {
  const start = (w, h, title) => '<svg viewBox="0 0 ' + w + ' ' + h + '" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="' + title + '，原创城市插画示意">';
  if (kind === 'hero') {
    return start(800, 600, '夜归街道') + '<rect width="800" height="600" fill="#dcd4ba"/><path d="M0 190L150 220 235 600H0Z" fill="#6a7062"/><path d="M0 325L175 310 235 600H0Z" fill="#313c37"/><path d="M400 80L800 20V600H282Z" fill="#3c4940"/><path d="M560 0H800V600H510Z" fill="#27332f"/><path d="M273 292L450 210 800 600H95Z" fill="#999b7f"/><path d="M357 300L400 280 740 600H565Z" fill="#d4b967"/><path d="M290 337L317 333 316 600H274Z" fill="#cbc6aa"/><path d="M440 0H502V280H440Z" fill="#c75135"/><path d="M450 24H491V80H450ZM450 100H491V155H450ZM450 176H491V230H450Z" fill="#d9c68b"/><rect x="569" y="100" width="72" height="95" fill="#d3bd70"/><rect x="665" y="80" width="75" height="95" fill="#414f45"/><rect x="565" y="225" width="72" height="83" fill="#59674f"/><rect x="665" y="214" width="75" height="83" fill="#d6c48d"/><path d="M623 97V195M566 147H643M710 214V300M664 253H742" stroke="#29362f" stroke-width="8"/><path d="M0 234L130 253 147 310 0 284Z" fill="#cfbea0"/><rect x="220" y="234" width="4" height="170" fill="#343c32"/><path d="M218 233H252" stroke="#343c32" stroke-width="5"/><circle cx="255" cy="235" r="11" fill="#dbbe69"/><path d="M218 420L264 420 284 445 210 445Z" fill="#c2bfa4"/><circle cx="365" cy="340" r="12" fill="#202c28"/><path d="M354 352L375 352 383 403 348 403Z" fill="#27342c"/><path d="M354 402L347 442M374 402L386 437" stroke="#27342c" stroke-width="8"/><path d="M360 444L455 548 493 548 374 442Z" fill="#596a57"/><path d="M520 425L570 441 590 468 543 454ZM637 538L717 565 747 600 663 584ZM320 475L370 491 382 512 331 494" fill="#e0c577"/><path d="M145 148L139 251M318 130L309 283M694 341L725 496M53 355L71 475" stroke="#ece4c2" stroke-width="2" opacity=".35"/></svg>';
  }
  if (kind === 'bus') {
    return start(600, 800, '末班车') + '<rect width="600" height="800" fill="#253f3d"/><rect x="50" y="80" width="128" height="340" fill="#344d46"/><rect x="224" y="20" width="320" height="435" fill="#1e3433"/><path d="M54 126H156V159H54ZM54 192H156V225H54ZM253 64H302V130H253ZM395 64H463V130H395ZM395 170H463V240H395" fill="#8d997b"/><path d="M0 480L600 405V800H0Z" fill="#526658"/><path d="M240 497L272 492 330 800H235Z" fill="#b9ac77"/><path d="M0 634L600 551V600L0 696Z" fill="#304a41"/><rect x="102" y="346" width="391" height="175" rx="17" fill="#c14d33"/><rect x="123" y="367" width="274" height="88" fill="#bdbd9a"/><path d="M193 367V455M267 367V455M339 367V455" stroke="#355049" stroke-width="10"/><rect x="414" y="367" width="57" height="127" fill="#2d4740"/><path d="M107 469H393" stroke="#e1b57a" stroke-width="6"/><circle cx="182" cy="521" r="26" fill="#213834"/><circle cx="418" cy="521" r="26" fill="#213834"/><rect x="471" y="473" width="21" height="16" fill="#e0ca8c"/><path d="M129 558L410 558 517 624 76 624Z" fill="#a46946" opacity=".6"/><path d="M90 684L304 654 343 694 103 731Z" fill="#bd9560"/><path d="M50 40L110 170M454 150L533 324M202 561L231 631M340 64L408 214M45 345L94 465" stroke="#829b86" stroke-width="3" opacity=".5"/></svg>';
  }
  if (kind === 'stairs') {
    return start(900, 600, '楼梯的灯') + '<rect width="900" height="600" fill="#b2b19a"/><path d="M0 0H300L580 600H0Z" fill="#5c6a59"/><path d="M450 0H900V600H580Z" fill="#36473c"/><path d="M95 600V545H176V490H257V435H338V380H419V325H500V270H580V214H662V159H742V600Z" fill="#d7cb9e"/><path d="M176 545H741M257 490H741M338 435H741M419 380H741M500 325H741M580 270H741M662 214H741" stroke="#8d9071" stroke-width="7"/><path d="M104 512L744 112" stroke="#293b32" stroke-width="9"/><path d="M170 470V374M335 367V272M501 263V166M667 160V64" stroke="#293b32" stroke-width="7"/><rect x="778" y="73" width="74" height="127" fill="#c8b565"/><path d="M815 74V200M780 137H850" stroke="#263b2f" stroke-width="7"/><path d="M0 250L294 600H0Z" fill="#465d4b"/><path d="M657 39L636 84 704 84Z" fill="#e2c572"/><path d="M669 0V39" stroke="#293d32" stroke-width="5"/><path d="M635 89L556 196 746 196 707 89Z" fill="#ddd09b" opacity=".13"/></svg>';
  }
  if (kind === 'window') {
    return start(500, 700, '还亮着的窗') + '<rect width="500" height="700" fill="#b16b4e"/><path d="M0 70H500M0 170H500M0 270H500M0 370H500M0 470H500M0 570H500M0 670H500" stroke="#a16049" stroke-width="3"/><path d="M120 0V700M360 0V700" stroke="#a16049" stroke-width="3"/><rect x="90" y="110" width="320" height="435" fill="#483f31"/><rect x="105" y="126" width="290" height="402" fill="#cebd7b"/><path d="M251 124V530M106 325H394" stroke="#414737" stroke-width="16"/><path d="M106 128L169 171 168 297 105 326ZM395 127L334 167V297L395 325" fill="#879575"/><path d="M110 347L169 365 169 499 110 526ZM394 345L337 365 337 501 394 526" fill="#849271"/><path d="M195 282L231 282 226 310 202 310Z" fill="#615e40"/><path d="M213 281L201 237M213 274L233 242M213 269L218 223" stroke="#546746" stroke-width="5"/><ellipse cx="196" cy="240" rx="12" ry="7" fill="#69774e"/><ellipse cx="236" cy="240" rx="13" ry="7" fill="#69774e"/><rect x="79" y="545" width="343" height="21" fill="#645845"/><path d="M94 566L415 566 475 700H28Z" fill="#dcb97b" opacity=".35"/><rect x="140" y="584" width="70" height="8" fill="#cfad70"/></svg>';
  }
  return start(1100, 800, '凌晨交叉口') + '<rect width="1100" height="800" fill="#41554b"/><path d="M0 0H1100L650 380 480 380Z" fill="#80917a"/><path d="M0 0L440 312 0 560Z" fill="#2b4038"/><path d="M1100 0L705 312 1100 540Z" fill="#253d36"/><path d="M460 280L620 280 1100 800H0Z" fill="#767d66"/><path d="M0 550L1100 390V535L0 695Z" fill="#5a6c59"/><path d="M52 693L180 679 123 741 0 754ZM225 675L359 660 322 725 185 740ZM414 652L545 638 531 705 390 721ZM601 632L730 619 741 687 599 701ZM792 610L921 598 958 666 814 679Z" fill="#d6c99a"/><path d="M490 339L518 337 408 800H353ZM600 338L621 338 834 800H785Z" fill="#cdb65a"/><rect x="154" y="197" width="10" height="264" fill="#c7c3a5"/><rect x="135" y="190" width="50" height="85" rx="5" fill="#253d33"/><circle cx="160" cy="213" r="12" fill="#bf593c"/><circle cx="160" cy="251" r="11" fill="#606d55"/><path d="M905 128V418" stroke="#b4b99c" stroke-width="9"/><path d="M900 131H830" stroke="#b4b99c" stroke-width="7"/><path d="M821 129L803 153H842Z" fill="#e1cb83"/><path d="M55 94L102 127V246L55 219ZM250 234L287 258V339L250 317ZM1004 92L1053 60V190L1004 216" fill="#a8ad80"/></svg>';
}

function workById(id) { return works.find(work => work.id === id); }
function assignedSlot(id) { return Object.keys(layout).find(slot => layout[slot] === id); }
function countLabel(count) { return String(count).padStart(2, '0'); }
function stateLabel(work) { return work.state === 'INSTALLED' ? '已布展' : '已接收'; }
function notify(message) {
  const element = document.getElementById('toast');
  element.textContent = message;
  element.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { element.hidden = true; }, 4200);
}
function feedback(message, tone = '') {
  const element = document.getElementById('layout-feedback');
  element.className = 'feedback' + (tone ? ' ' + tone : '');
  element.textContent = message;
}
function renderLibrary() {
  document.getElementById('artwork-list').innerHTML = works.map(work =>
    '<button class="artwork-choice ' + (selected === work.id ? 'selected' : '') + '" data-select="' + work.id + '" aria-pressed="' + (selected === work.id) + '"' + (work.state === 'INSTALLED' ? ' disabled' : '') + '><span class="art-mini">' + cityArt(work.id) + '</span><span><strong>' + work.title + '</strong><small>' + work.width + ' × ' + work.height + ' mm</small><span class="state-label">' + (work.state === 'INSTALLED' ? '已安装 · 位置锁定' : '已接收 · 可排布') + '</span></span></button>'
  ).join('');
}
function renderSelection() {
  const work = workById(selected);
  document.getElementById('selection-preview').innerHTML = '<div class="selection-preview-art">' + cityArt(work.id) + '</div><h3>' + work.title + '</h3><dl class="selection-facts"><div><dt>实物尺寸</dt><dd>' + work.width + ' × ' + work.height + '</dd></div><div><dt>展示方式</dt><dd>壁挂</dd></div><div><dt>当前物况</dt><dd>正常</dd></div><div><dt>当前展位</dt><dd>' + (assignedSlot(work.id) || '尚未安排') + '</dd></div></dl>';
  document.getElementById('remove-assignment').disabled = !assignedSlot(work.id) || work.state === 'INSTALLED';
}
function renderSlots() {
  document.querySelectorAll('[data-slot]').forEach(button => {
    const name = button.dataset.slot;
    const slot = slots[name];
    const work = workById(layout[name]);
    button.className = 'slot' + (work ? (work.state === 'INSTALLED' ? ' is-locked' : ' is-filled') : '');
    button.setAttribute('aria-label', name + ' 展位，最大 ' + slot.width + ' 乘 ' + slot.height + ' 毫米，' + (work ? work.title + (work.state === 'INSTALLED' ? '，已安装锁定' : '，已分配') : '空闲'));
    button.innerHTML = (work ? '<span class="slot-art">' + cityArt(work.id) + '</span>' : '<span class="slot-plus" aria-hidden="true">＋</span>') + '<span><strong>' + name + '</strong><small>' + slot.width + ' × ' + slot.height + ' mm</small>' + (work ? '<em>' + (work.state === 'INSTALLED' ? '已安装 · 锁定' : work.title) + '</em>' : '<small>点击分配</small>') + '</span>';
  });
}
function renderTable() {
  document.getElementById('loan-rows').innerHTML = works.map(work => '<tr><td><span class="loan-work"><span class="loan-thumb">' + cityArt(work.id) + '</span><span>' + work.title + '<small>' + work.code + '</small></span></span></td><td>' + work.owner + '</td><td><span class="pill ' + (work.state === 'INSTALLED' ? 'green' : 'neutral') + '">' + stateLabel(work) + '</span></td><td>' + (assignedSlot(work.id) || '待安排') + '</td><td><button class="text-link" data-loan="' + work.id + '">查看档案</button></td></tr>').join('');
  document.getElementById('stat-layout').innerHTML = countLabel(Object.keys(layout).length) + '<em>/04</em>';
}
function checks() {
  const placed = Object.keys(layout).length;
  return [
    { title: '借展确认', detail: '4 / 4 件实物已获批准，约定借期已确认。', done: true },
    { title: '入场交接', detail: '4 / 4 件实物已接收，保管人和入场记录齐全。', done: true },
    { title: '展位安排', detail: placed + ' / 4 件已安排展位。根据当前草图即时更新。', done: placed === 4, action: '安排展位', view: 'planner' },
    { title: '实际安装', detail: '1 / 4 件完成安装，另 3 件需现场确认。', done: false, action: '查看记录', view: 'loan' },
    { title: '作品展签', detail: '4 / 4 件示例的作品标题、作者与说明齐全。', done: true },
    { title: '未结异常', detail: '当前筹备示例没有未结异常，开展时仍需重查。', done: true }
  ];
}
function renderReadiness() {
  const items = checks();
  const completed = items.filter(item => item.done).length;
  document.getElementById('checks-count').innerHTML = completed + '<span>/6</span>';
  document.getElementById('checks-description').textContent = '还有 ' + (items.length - completed) + ' 项准备未完成，先处理缺项再开展。';
  document.getElementById('checks-progress').style.width = (completed / items.length * 100) + '%';
  document.getElementById('checklist').innerHTML = items.map(item => '<div class="check-row"><span class="check-status' + (item.done ? '' : ' pending') + '" aria-label="' + (item.done ? '已完成' : '未完成') + '">' + (item.done ? '✓' : '·') + '</span><div><h3>' + item.title + '</h3><p>' + item.detail + '</p></div>' + (item.action && !item.done ? '<button class="text-link" data-view="' + item.view + '">' + item.action + ' →</button>' : '<span class="pill green">已就绪</span>') + '</div>').join('');
  document.getElementById('readiness-feedback').className = 'feedback';
  document.getElementById('readiness-feedback').textContent = '点击“检查开展条件”可查看当前草图的缺项。';
}
function renderLayout() {
  renderLibrary(); renderSlots(); renderSelection(); renderTable(); renderReadiness();
  const dirty = JSON.stringify(layout) !== JSON.stringify(savedLayout);
  document.getElementById('layout-version').textContent = '草图版本 ' + layoutVersion + ' · ' + (dirty ? '有未暂存的修改' : '未修改');
}
function assign(slotName) {
  const slot = slots[slotName];
  const work = workById(selected);
  if (!slot || !work) return;
  if (layout[slotName] && layout[slotName] !== work.id) {
    const occupant = workById(layout[slotName]);
    feedback(slotName + ' 已分配给《' + occupant.title + '》' + (occupant.state === 'INSTALLED' ? '，且已安装。请先完成撤下交接，不能直接覆盖。' : '。请先移出原分配，再安排另一件实物。'), 'error');
    return;
  }
  if (work.width > slot.width || work.height > slot.height) {
    feedback('尺寸不匹配：《' + work.title + '》为 ' + work.width + ' × ' + work.height + ' mm；' + slotName + ' 最大为 ' + slot.width + ' × ' + slot.height + ' mm。请选择更合适的展位。', 'error');
    return;
  }
  if (assignedSlot(work.id) === slotName) { feedback('《' + work.title + '》已经安排在 ' + slotName + '，没有产生重复分配。'); return; }
  const previous = assignedSlot(work.id);
  if (previous) delete layout[previous];
  layout[slotName] = work.id;
  renderLayout();
  feedback('已将《' + work.title + '》安排到 ' + slotName + '。尺寸检查通过；这只是当前页面的草图修改。', 'success');
}
function showLoan(workId = 'stairs') {
  const work = workById(workId) || works[1];
  document.getElementById('loan-record-number').textContent = 'LN-202611-0' + work.number;
  document.getElementById('loan-art').innerHTML = cityArt(work.id);
  document.getElementById('intake-art').innerHTML = cityArt(work.id);
  document.getElementById('loan-art-title').textContent = work.title;
  document.getElementById('loan-art-code').textContent = work.code + ' · 装裱件 01';
  document.getElementById('loan-art-facts').innerHTML = '<div><dt>提供者</dt><dd>' + work.owner + '</dd></div><div><dt>当前保管人</dt><dd>陈雨 / 现场人员</dd></div><div><dt>实物尺寸</dt><dd>' + work.width + ' × ' + work.height + ' mm</dd></div><div><dt>当前物况</dt><dd>正常</dd></div><div><dt>约定归还</dt><dd>2026.11.20</dd></div>';
  document.getElementById('loan-state').textContent = stateLabel(work) + ' · 归还尚未发生';
  const rows = [
    ['11.03 / 09:10', '提交借展申请', work.owner + ' 提交了实物资料，并同意本次借展日期。'],
    ['11.04 / 14:30', '借展已批准', '林川确认借展；实体实物的约定日期占用已建立。'],
    ['11.05 / 10:20', '完成入场交接', '陈雨接收实物，记录物况正常，当前保管人已更新。']
  ];
  if (work.state === 'INSTALLED') rows.push(['11.05 / 14:00', '完成现场安装', '陈雨确认已安装于 B01；位置保持锁定，调整前须记录撤下。']);
  document.getElementById('loan-timeline').innerHTML = rows.map(row => '<li><time>' + row[0] + '</time><div><strong>' + row[1] + '</strong><p>' + row[2] + '</p></div></li>').join('');
}

const viewNames = ['public', 'workbench', 'planner', 'loan', 'readiness'];
function showView(name, setHash = true) {
  if (!viewNames.includes(name)) name = 'public';
  document.querySelectorAll('.page').forEach(page => { page.hidden = page.id !== 'view-' + name; page.classList.toggle('active', !page.hidden); });
  document.querySelectorAll('nav [data-view]').forEach(button => {
    if (button.dataset.view === name) button.setAttribute('aria-current', 'page');
    else button.removeAttribute('aria-current');
  });
  if (setHash && location.hash !== '#' + name) history.replaceState(null, '', '#' + name);
  window.scrollTo({ top: 0, behavior: 'instant' });
  document.title = ({ public: '发现展览', workbench: '策展工作台', planner: '二维策展台', loan: '展品流转', readiness: '准备检查' })[name] + ' · 一日策展交互草图';
}
document.addEventListener('click', event => {
  const navigate = event.target.closest('[data-view]');
  if (navigate) { showView(navigate.dataset.view); return; }
  const choice = event.target.closest('[data-select]');
  if (choice && !choice.disabled) {
    selected = choice.dataset.select;
    renderLibrary(); renderSelection();
    feedback('已选择《' + workById(selected).title + '》。点击平面图中的展位进行分配。');
    return;
  }
  const slot = event.target.closest('[data-slot]');
  if (slot) { assign(slot.dataset.slot); return; }
  const loan = event.target.closest('[data-loan]');
  if (loan) { showLoan(loan.dataset.loan); showView('loan'); }
});
document.getElementById('explore-featured').addEventListener('click', () => document.getElementById('featured-exhibition').scrollIntoView({ behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth', block: 'start' }));
document.getElementById('save-layout').addEventListener('click', () => {
  if (JSON.stringify(layout) === JSON.stringify(savedLayout)) { notify('当前没有新的草图修改。'); return; }
  savedLayout = { ...layout }; layoutVersion += 1; renderLayout();
  feedback('当前草图已在本页暂存。刷新页面后恢复初始布局；未写入数据库。', 'success');
  notify('已暂存本页草图 · 版本 ' + layoutVersion);
});
document.getElementById('reset-layout').addEventListener('click', () => {
  layout = { ...initialLayout }; savedLayout = { ...initialLayout }; selected = 'bus'; layoutVersion = 1; renderLayout();
  feedback('已恢复初始草图。B01 的已安装实物保持原位，其余展位为空。');
});
document.getElementById('remove-assignment').addEventListener('click', () => {
  const previous = assignedSlot(selected);
  if (!previous || workById(selected).state === 'INSTALLED') return;
  delete layout[previous]; renderLayout();
  feedback('已移出《' + workById(selected).title + '》的草图分配。实际安装和交接记录未被更改。');
});
document.getElementById('check-readiness').addEventListener('click', () => {
  const missing = checks().filter(item => !item.done).map(item => item.title);
  const element = document.getElementById('readiness-feedback');
  element.className = 'feedback error';
  element.textContent = '草图检查未通过：' + missing.join('、') + '尚未完成。真实开展操作必须重新从后端获取检查结果。';
});
window.addEventListener('hashchange', () => showView(location.hash.slice(1), false));
document.querySelectorAll('[data-art]').forEach(element => { element.innerHTML = cityArt(element.dataset.art); });
document.getElementById('public-gallery').innerHTML = works.map(work => '<article class="gallery-card"><div class="gallery-art">' + cityArt(work.id) + '</div><div class="gallery-caption"><div><h3>' + work.title + '</h3><p>城市插画示意 / ' + work.owner + '（虚构）</p></div><span>' + work.number + '</span></div></article>').join('');
renderLayout(); showLoan(); showView(location.hash.slice(1), false);
