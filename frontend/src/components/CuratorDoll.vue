<script setup>
import { onMounted, onBeforeUnmount, ref, watch } from 'vue';
const props = defineProps({ reading: Boolean, paused: Boolean, active: { type: Boolean, default: true } });
const host = ref(null), failed = ref(false);
let renderer, scene, camera, doll, head, eyes, waveArm, waveElbow, waveWrist, book, pages, raf, observer, intersection;
let reduced, disposed = false, visible = true, lastFrame = 0, elapsed = 0, greetStart = .45, targetX = 0, targetY = 0;
let gazeX = 0, gazeY = 0, readingBlend = 0;
let THREE;
function greet() {
  if (elapsed - greetStart < 2.8 || props.reading || props.paused || reduced?.matches) return;
  greetStart = elapsed; draw();
}
function pointer(event) {
  const box = host.value.getBoundingClientRect();
  targetX = Math.max(-1, Math.min(1, (event.clientX - box.left) / box.width * 2 - 1));
  targetY = Math.max(-1, Math.min(1, (event.clientY - box.top) / box.height * 2 - 1));
  draw();
}
function resetPointer() { targetX = 0; targetY = 0; }
function material(color, grain = true) {
  const m = new THREE.MeshStandardMaterial({ color, roughness: .94, metalness: 0 });
  if (grain) m.onBeforeCompile = shader => {
    shader.fragmentShader = shader.fragmentShader.replace('#include <roughnessmap_fragment>',
      '#include <roughnessmap_fragment>\n float fibre = fract(sin(dot(gl_FragCoord.xy,vec2(12.9898,78.233)))*43758.5453); diffuseColor.rgb *= .965 + .035*fibre;');
  };
  return m;
}
function mesh(geometry, mat, parent, position = [0,0,0], scale = [1,1,1]) {
  const m = new THREE.Mesh(geometry,mat); m.position.set(...position); m.scale.set(...scale);
  m.castShadow = true; m.receiveShadow = true; parent.add(m); return m;
}
function ball(parent,mat,position,scale) { return mesh(new THREE.SphereGeometry(1,32,24),mat,parent,position,scale); }
function slab(parent,mat,points,depth,z) {
  const s = new THREE.Shape(); points.forEach(([x,y],i)=> i ? s.lineTo(x,y) : s.moveTo(x,y)); s.closePath();
  return mesh(new THREE.ExtrudeGeometry(s,{depth,bevelEnabled:true,bevelSegments:3,steps:1,bevelSize:.018,bevelThickness:.018}),mat,parent,[0,0,z]);
}
function rounded(parent,mat,w,h,d,position,r=.035) {
  const s = new THREE.Shape(), x=-w/2, y=-h/2;
  s.moveTo(x+r,y);s.lineTo(x+w-r,y);s.quadraticCurveTo(x+w,y,x+w,y+r);
  s.lineTo(x+w,y+h-r);s.quadraticCurveTo(x+w,y+h,x+w-r,y+h);
  s.lineTo(x+r,y+h);s.quadraticCurveTo(x,y+h,x,y+h-r);s.lineTo(x,y+r);s.quadraticCurveTo(x,y,x+r,y);
  return mesh(new THREE.ExtrudeGeometry(s,{depth:d,bevelEnabled:true,bevelSegments:3,bevelSize:.018,bevelThickness:.018}),mat,parent,[position[0],position[1],position[2]-d/2]);
}
function build() {
  const cream=material('#eed5aa'), paper=material('#e5d5b8'), sage=material('#7f8e72'), collar=material('#96a083');
  const red=material('#b45b3f'), ink=material('#35352e'), hair=material('#49473c'), ochre=material('#c6a568'), cheek=material('#dba187');
  doll=new THREE.Group();scene.add(doll);doll.rotation.y=-.17;
  // Model is assembled in world units with real depth; all texture and geometry stay local.
  for (const side of [-1,1]) {
    const trouser=mesh(new THREE.CylinderGeometry(.185,.23,.76,32),paper,doll,[side*.225,.60,0],[1,1,1.07]);
    trouser.rotation.z=side*-.025;
    ball(doll,ink,[side*.23,.18,.10],[.23,.15,.35]);
    ball(doll,ink,[side*.23,.095,.10],[.235,.05,.35]);
  }
  const outline = [[0,0],[.43,0],[.47,.08],[.43,.55],[.36,.96],[.24,1.16],[.15,1.20],[0,1.20]];
  mesh(new THREE.LatheGeometry(outline.map(([x,y])=>new THREE.Vector2(x,y)),48),sage,doll,[0,.96,0],[1,1,.75]);
  ball(doll,cream,[0,2.22,0],[.14,.20,.13]);
  slab(doll,paper,[[-.19,2.12],[.19,2.12],[0,1.73]],.015,.28);
  slab(doll,collar,[[-.20,2.17],[-.36,1.98],[-.14,1.69],[-.04,1.92]],.035,.32);
  slab(doll,collar,[[.20,2.17],[.34,1.98],[.10,1.78],[-.06,1.59],[.02,1.95]],.04,.35);
  rounded(doll,ochre,.25,.28,.04,[-.23,1.25,.322]);
  rounded(doll,ochre,.27,.09,.05,[-.23,1.38,.35]);
  for(const y of [1.45,1.15]) ball(doll,ink,[.015,y,.345],[.045,.045,.022]);
  // Head pivot provides gaze, nodding and reading motion.
  head=new THREE.Group();head.position.set(0,2.77,0);doll.add(head);
  ball(head,hair,[0,.01,-.13],[.65,.63,.52]);
  ball(head,cream,[0,-.015,.135],[.535,.56,.465]);
  for(const side of [-1,1]) {
    ball(head,hair,[side*.51,-.20,-.025],[.18,.37,.32]);
    ball(head,cream,[side*.525,-.045,.15],[.12,.155,.085]);
    ball(head,cheek,[side*.32,-.15,.535],[.09,.05,.012]);
  }
  eyes=[];
  for(const side of [-1,1]) eyes.push(ball(head,ink,[side*.205,.045,.565],[.037,.05,.026]));
  ball(head,cream,[0,-.055,.607],[.053,.055,.045]);
  const smile=new THREE.CatmullRomCurve3([new THREE.Vector3(-.12,-.19,.559),new THREE.Vector3(0,-.235,.58),new THREE.Vector3(.12,-.19,.559)]);
  mesh(new THREE.TubeGeometry(smile,20,.012,6,false),red,head);
  // Three sculpted bangs bridge the beret rim and face without a painted facial texture.
  [[-.31,.31,.43,.24,.17,-.42],[-.05,.37,.48,.27,.16,-.36],[.24,.37,.41,.24,.16,-.45]].forEach(([x,y,z,sx,sy,rz])=>{
    const m=ball(head,hair,[x,y,z],[sx,sy,.12]);m.rotation.z=rz;
  });
  const hat=new THREE.Group();hat.position.set(-.025,.47,-.015);hat.rotation.z=-.13;head.add(hat);
  ball(hat,red,[0,.09,0],[.69,.27,.55]);
  mesh(new THREE.TorusGeometry(.49,.055,12,48),red,hat,[0,-.025,0]).rotation.x=Math.PI/2;
  const stem=mesh(new THREE.CapsuleGeometry(.045,.10,5,12),red,hat,[.10,.36,0]);stem.rotation.z=-.25;
  const ticket=rounded(hat,paper,.16,.24,.035,[.43,.10,.40],.015);ticket.rotation.z=.25;
  slab(hat,cream,[[.35,.22],[.51,.20],[.49,.08]],.012,.44);
  function arm(side) {
    const g=new THREE.Group();g.position.set(side*.38,2.04,0);doll.add(g);
    const sleeve=mesh(new THREE.CapsuleGeometry(.135,.16,8,20),sage,g,[0,-.18,0]);sleeve.scale.z=.90;
    const elbow=new THREE.Group();elbow.position.set(0,-.34,0);g.add(elbow);
    mesh(new THREE.CapsuleGeometry(.12,.14,8,20),sage,elbow,[0,-.12,0]);
    ball(elbow,sage,[0,0,0],[.125,.13,.12]);
    const wrist=new THREE.Group();wrist.position.set(0,-.27,.02);elbow.add(wrist);
    // A continuous clay mitten silhouette: joined fingers, soft thumb, no dangling cylinders.
    ball(wrist,cream,[0,-.075,.015],[.092,.135,.065]);
    const thumb=ball(wrist,cream,[side*-.075,-.055,.04],[.046,.072,.046]);thumb.rotation.z=side*.35;
    return {g,wrist,elbow};
  }
  const left=arm(-1);waveArm=left.g;waveElbow=left.elbow;waveWrist=left.wrist;waveArm.rotation.z=-.15;
  // Holding arm is sculpted along the actual shoulder → elbow → cuff → book edge.
  // It remains visible around the book, with the palm underneath and thumb around the edge.
  const holdingCurve=new THREE.CatmullRomCurve3([
    new THREE.Vector3(.36,2.03,0),new THREE.Vector3(.51,1.86,.035),
    new THREE.Vector3(.55,1.62,.15),new THREE.Vector3(.43,1.45,.36)]);
  mesh(new THREE.TubeGeometry(holdingCurve,32,.13,16,false),sage,doll);
  ball(doll,sage,[.36,2.02,0],[.15,.18,.14]);
  const cuff=ball(doll,collar,[.425,1.45,.38],[.135,.105,.12]);cuff.rotation.z=-.6;
  const palm=ball(doll,cream,[.33,1.385,.48],[.125,.072,.10]);palm.rotation.z=-.20;
  const thumb=ball(doll,cream,[.33,1.46,.535],[.045,.09,.048]);thumb.rotation.z=-.30;
  book=new THREE.Group();book.position.set(.11,1.71,.43);book.rotation.set(-.07,-.06,-.055);doll.add(book);
  rounded(book,red,.43,.66,.11,[0,0,0]);
  rounded(book,paper,.36,.59,.112,[.005,.005,0]);
  rounded(book,red,.43,.66,.025,[0,0,.075]);
  rounded(book,paper,.21,.025,.009,[0,.20,.095],.005);
  pages=new THREE.Group();book.add(pages);pages.visible=false;
  const page=rounded(pages,paper,.36,.57,.018,[-.34,0,.06]);page.rotation.y=-.40;
  // Contact shadow comes from the actual mesh, not a bitmap backdrop.
  const ground=mesh(new THREE.PlaneGeometry(200,200),new THREE.ShadowMaterial({opacity:.12}),scene,[0,.025,0]);
  ground.rotation.x=-Math.PI/2;ground.castShadow=false;
}
function resize() {
  if (!renderer || !host.value) return;
  const {width,height}=host.value.getBoundingClientRect(); if(!width||!height)return;
  renderer.setSize(width,height,false);
  const half=1.88; camera.left=-half*width/height;camera.right=half*width/height;
  camera.top=half;camera.bottom=-half;camera.updateProjectionMatrix();draw();
}
function draw(now=performance.now()) {
  if(disposed||failed.value||!renderer||!head||!reduced)return;
  cancelAnimationFrame(raf);
  const dt=Math.min((now-lastFrame)/1000,.06);lastFrame=now;
  const motion=!props.paused&&!reduced.matches;
  if(motion&&visible&&props.active)elapsed+=dt;
  const ease=1-Math.exp(-dt*6);
  gazeX+=(targetX-gazeX)*ease;gazeY+=(targetY-gazeY)*ease;
  readingBlend+=((props.reading?1:0)-readingBlend)*ease;
  if(!motion) readingBlend=props.reading?1:0;
  doll.position.y=0; // Keep both feet planted; breathing belongs in the face and shoulders.
  doll.rotation.y=-.17;
  head.rotation.y=motion?gazeX*.14*(1-readingBlend):0;
  head.rotation.x=readingBlend*.16+(motion?gazeY*.045*(1-readingBlend):0);
  head.rotation.z=-readingBlend*.025;
  const t=elapsed-greetStart;
  const smooth=x=>{const v=Math.max(0,Math.min(1,x));return v*v*(3-2*v);};
  const wave=motion&&!props.reading?smooth(t/.55)*(1-smooth((t-1.65)/.65)):0;
  waveArm.rotation.z=-.15-wave*.9;
  waveElbow.rotation.z=-.05-wave*(1.52+Math.sin(Math.max(0,t-.55)*6)*.035);
  waveArm.rotation.x=0;
  waveWrist.rotation.z=wave*Math.sin(Math.max(0,t-.55)*6)*.15;
  const blinkTime=elapsed%5.1;
  const blink=motion ? 1-.88*Math.sin(Math.max(0,Math.min(1,(blinkTime-4.80)/.24))*Math.PI) : 1;
  eyes.forEach(e=>e.scale.y=.05*blink);
  // The supporting hand and book keep their contact throughout the reading pose.
  book.rotation.x=-.07;pages.visible=false;
  renderer.render(scene,camera);
  if(motion&&visible&&props.active&&!document.hidden)raf=requestAnimationFrame(draw);
}
function visibilityChanged() { lastFrame=performance.now();draw(); }
watch(()=>[props.paused,props.reading,props.active],()=>draw());
onMounted(async()=>{
  try {
    THREE=await import('three'); if(disposed)return;
    renderer=new THREE.WebGLRenderer({alpha:true,antialias:true,powerPreference:'low-power'});
    renderer.setPixelRatio(Math.min(window.devicePixelRatio,1.75));
    renderer.setClearColor(0x000000,0);renderer.outputColorSpace=THREE.SRGBColorSpace;
    renderer.toneMapping=THREE.ACESFilmicToneMapping;renderer.toneMappingExposure=1.25;
    renderer.shadowMap.enabled=true;renderer.shadowMap.type=THREE.PCFSoftShadowMap;
    renderer.domElement.setAttribute('aria-hidden','true');host.value.appendChild(renderer.domElement);
    scene=new THREE.Scene();camera=new THREE.OrthographicCamera(-1.5,1.5,1.9,-1.9,.1,50);
    camera.position.set(0,2.35,8);camera.lookAt(0,1.78,0);
    scene.add(new THREE.HemisphereLight('#fff5de','#969780',2.3));
    const light=new THREE.DirectionalLight('#fff2db',3);light.position.set(-3,6,5);light.castShadow=true;
    light.shadow.mapSize.set(512,512);light.shadow.camera.left=-3;light.shadow.camera.right=3;light.shadow.camera.top=4;light.shadow.camera.bottom=-1;light.shadow.bias=-.001;scene.add(light);
    const fill=new THREE.DirectionalLight('#e9efe4',1);fill.position.set(3,2,-3);scene.add(fill);
    build();reduced=window.matchMedia('(prefers-reduced-motion: reduce)');reduced.addEventListener('change',visibilityChanged);
    observer=new ResizeObserver(resize);observer.observe(host.value);
    intersection=new IntersectionObserver(entries=>{visible=entries[0].isIntersecting;draw();});intersection.observe(host.value);
    document.addEventListener('visibilitychange',visibilityChanged);resize();
  }catch { failed.value=true;renderer?.domElement.remove();renderer?.dispose();renderer=null; }
});
onBeforeUnmount(()=>{
  disposed=true;cancelAnimationFrame(raf);observer?.disconnect();intersection?.disconnect();
  reduced?.removeEventListener('change',visibilityChanged);document.removeEventListener('visibilitychange',visibilityChanged);
  const geometries=new Set(),materials=new Set();scene?.traverse(o=>{if(o.geometry)geometries.add(o.geometry);if(o.material)materials.add(o.material);});
  geometries.forEach(g=>g.dispose());materials.forEach(m=>m.dispose());renderer?.dispose();renderer?.forceContextLoss();
});
defineExpose({greet});
</script>
<template>
  <span ref="host" class="curator-doll" role="img" aria-label="立体小一：戴陶土色贝雷帽、穿绿外套的策展员" @pointermove="pointer" @pointerleave="resetPointer" @pointerenter="greet">
    <img v-if="failed" src="/art/assistant/xiaoyi-clay-concept.png" alt="" />
  </span>
</template>
<style scoped>
.curator-doll { display: block; width: 100%; height: 100%; }
.curator-doll :deep(canvas), .curator-doll img { width: 100%; height: 100%; display: block; object-fit: contain; }
</style>
