import { ref, watch } from 'vue';
import { auth } from './api';

export const itemKey = card => [card.kind, card.showId, card.id].join('/');
const publicItem = c => c && ['show','art'].includes(c.kind) && /^\d+$/.test(c.id) && /^\d+$/.test(c.showId);
export function pathOf(c) {
  if (publicItem(c)) return '/exhibitions/' + c.showId + (c.kind === 'art' ? '#artwork-' + c.id : '');
  if (c.kind === 'loan' && /^\d+$/.test(c.id)) return '/loans/' + c.id;
  return ({ guide:'/guide', login:'/login', desk:'/workspace?tab=loans' })[c.kind] || '/guide';
}
export function useCollection() {
  const list = ref([]), ephemeral = ref(false);
  let key;
  watch(() => auth.user?.id, id => {
    key = 'yiri.visit.v1.' + (id || 'guest');
    try { list.value = JSON.parse(localStorage.getItem(key) || '[]').filter(publicItem).slice(0,40); }
    catch { list.value = []; ephemeral.value = true; }
  }, { immediate: true });
  function persist() {
    try { localStorage.setItem(key, JSON.stringify(list.value)); }
    catch { ephemeral.value = true; }
  }
  function has(card) { return list.value.some(item => itemKey(item) === itemKey(card)); }
  function remove(card) {
    list.value = list.value.filter(item => itemKey(item) !== itemKey(card)); persist();
  }
  function add(cards) {
    for (const item of cards) {
      if (publicItem(item) && !has(item) && list.value.length < 40) {
        list.value.push({ ...item, detail:item.detail.split(' · 第 ')[0] });
      }
    }
    persist();
  }
  function move(index, by) {
    if(index + by < 0 || index + by >= list.value.length) return;
    list.value.splice(index + by, 0, ...list.value.splice(index,1)); persist();
  }
  function exportList() {
    const rows = list.value.map((c,i) => (i+1) + '  ' + c.title + '\n' + c.detail +
      (c.fromDate ? '\n' + c.fromDate + ' 至 ' + c.toDate : '') + '\n' + location.origin + pathOf(c));
    saveFile('一日策展-我的看展路线.txt','text/plain;charset=utf-8','\ufeff一日策展 · 我的看展路线\n\n' + rows.join('\n\n') + '\n\n展览为课程案例。链接需在平台运行时打开。');
  }
  return {list, ephemeral, add, remove, has, move, exportList};
}
function saveFile(name, type, data) {
  const href = URL.createObjectURL(new Blob([data],{type}));
  const anchor = document.createElement('a');
  anchor.href = href; anchor.download = name; anchor.click();
  setTimeout(() => URL.revokeObjectURL(href), 5000);
}
export function calendar(card) {
  if (card.kind !== 'show' || !card.fromDate || !card.toDate) return;
  const escape = s => String(s).replace(/[\\;,]/g, c => '\\' + c).replace(/\r\n?|\n/g,'\\n');
  const last = new Date(card.toDate + 'T00:00:00Z');
  last.setUTCDate(last.getUTCDate()+1);
  const stamp = d => d.toISOString().replace(/[-:]/g,'').replace(/\.\d{3}/,'');
  const lines = ['BEGIN:VCALENDAR','VERSION:2.0','PRODID:-//Yiri//Exhibition//ZH','BEGIN:VEVENT',
    'UID:show-'+ card.id +'@yiri.local','DTSTAMP:'+stamp(new Date()),
    'DTSTART;VALUE=DATE:'+card.fromDate.replaceAll('-',''),'DTEND;VALUE=DATE:'+stamp(last).slice(0,8),
    'SUMMARY:'+escape('一日策展（课程案例）· '+card.title),'LOCATION:'+escape(card.detail.split(' · ').slice(0,2).join(' · ')),
    'TRANSP:TRANSPARENT','END:VEVENT','END:VCALENDAR',''];
  const fold = s => {
    let line='', length=0;
    for(const ch of s) {
      const n = new TextEncoder().encode(ch).length;
      if(length+n>74){line+='\r\n ';length=1;}
      length+=n;line+=ch;
    }
    return line;
  };
  saveFile('一日策展-展期.ics','text/calendar;charset=utf-8',lines.map(fold).join('\r\n'));
}
