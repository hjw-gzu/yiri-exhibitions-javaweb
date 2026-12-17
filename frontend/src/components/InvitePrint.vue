<script setup>
import {ref} from 'vue';
import {mediaUrl} from '../api';
const props=defineProps({show:Object});
const modal=ref(null), art=ref(null), note=ref(''), tone=ref('#bed8e8');
defineExpose({open(){note.value='';modal.value.showModal()}});
async function download(){
  try{
    await art.value.decode();
    const s=props.show, image=art.value, canvas=document.createElement('canvas');
    canvas.width=1080;canvas.height=1440;
    const x=canvas.getContext('2d');
    x.fillStyle=tone.value;x.fillRect(0,0,1080,1440);
    x.fillStyle='#0a0a0a';x.fillRect(57,59,980,1340);
    x.fillStyle='#fffdf6';x.fillRect(44,44,980,1340);
    x.lineWidth=6;x.strokeRect(44,44,980,1340);
    x.fillStyle='#0a0a0a';x.font='900 48px "Microsoft YaHei",sans-serif';
    x.fillText('一日策展',94,142);x.font='bold 30px monospace';x.fillText('YIRI  /  OPEN CALL',640,138);
    x.fillStyle=tone.value;x.fillRect(94,198,880,668);
    const r=Math.min(880/image.naturalWidth,668/image.naturalHeight),w=image.naturalWidth*r,h=image.naturalHeight*r;
    x.drawImage(image,534-w/2,532-h/2,w,h);x.strokeRect(94,198,880,668);
    x.fillStyle='#111';x.font='900 70px "Microsoft YaHei",sans-serif';
    const parts=[];let line='';
    for(const ch of s.title){if(x.measureText(line+ch).width>875){parts.push(line);line=''}line+=ch}
    if(line) parts.push(line);
    if(parts.length>2) {note.value='标题超过两行，建议先精简标题再生成海报。';return}
    parts.forEach((v,i)=>x.fillText(v,94,975+i*85));
    x.font='bold 38px "Microsoft YaHei",sans-serif';x.fillText(s.venueName,94,1146,870);
    x.fillText(s.openingDate+'   —   '+s.closingDate,94,1210);
    x.setLineDash([12,10]);x.lineWidth=3;x.beginPath();x.moveTo(44,1254);x.lineTo(1024,1254);x.stroke();
    x.font='bold 32px "Microsoft YaHei",sans-serif';x.fillText('作品征集  /  在「一日策展」搜索展名并申请参展',94,1337,875);
    const a=document.createElement('a');a.href=canvas.toDataURL('image/png');a.download='一日策展-征集邀请-'+s.id+'.png';a.click();note.value='已生成 1080 × 1440 的邀请函。';
  }catch{note.value='封面暂时无法读取，请检查图片后重试。'}
}
</script>
<template>
  <dialog class="invitation" ref="modal" aria-labelledby="invitation-title">
    <header><h3 id="invitation-title">征集邀请函</h3><button class="quiet-btn" @click="modal.close()">关闭</button></header>
    <article :style="{backgroundColor:tone}">
      <div><strong>一日策展</strong><span>OPEN CALL</span></div>
      <img ref="art" :src="mediaUrl(show.coverUrl)" alt="本展封面"/>
      <h4>{{show.title}}</h4><p>{{show.venueName}}</p><p>{{show.openingDate}} — {{show.closingDate}}</p>
      <small>在「一日策展」搜索展名并申请参展</small>
    </article>
    <div class="quick-dates"><button v-for="[value,name] in [['#bed8e8','雾蓝'],['#f5e4aa','奶油黄']]" :key="value" @click="tone=value" :aria-pressed="tone===value">{{name}}</button><button class="print-btn" @click="download">下载邀请函</button></div>
    <p role="status">{{note}}</p>
  </dialog>
</template>
