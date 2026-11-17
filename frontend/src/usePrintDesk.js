import { onBeforeUnmount, onMounted, ref } from 'vue';

// The paper composition follows native scroll. No wheel interception or idle loop.
export function usePrintDesk() {
  const scene = ref(null);
  const visible = ref(false);
  let frame = 0, observer, motion, desktop, finePointer;
  const update = () => {
    frame = 0;
    const element = scene.value;
    if (!element) return;
    const rect = element.getBoundingClientRect();
    const active = !motion.matches && desktop.matches;
    const distance = Math.max(1, rect.height - (innerHeight - 120));
    const progress = active ? Math.min(1, Math.max(0, (114 - rect.top) / distance)) : 0;
    element.style.setProperty('--desk-open', progress.toFixed(4));
    element.style.setProperty('--desk-rx', '0deg');
    element.style.setProperty('--desk-ry', '0deg');
  };
  const schedule = () => { if (!frame && !document.hidden) frame = requestAnimationFrame(update); };
  const pointer = (event) => {
    if (motion.matches || !finePointer.matches || event.target.closest('button, input, textarea, select')) return;
    const stage = scene.value?.querySelector('.folio-stage');
    if (!stage) return;
    const box = stage.getBoundingClientRect();
    if (event.clientX < box.left || event.clientX > box.right || event.clientY < box.top || event.clientY > box.bottom) {
      resetPointer(); return;
    }
    const x = Math.min(1, Math.max(-1, (event.clientX - box.left) / box.width * 2 - 1));
    const y = Math.min(1, Math.max(-1, (event.clientY - box.top) / box.height * 2 - 1));
    scene.value.style.setProperty('--desk-rx', `${-y * 3}deg`);
    scene.value.style.setProperty('--desk-ry', `${x * 4}deg`);
  };
  const resetPointer = () => {
    scene.value?.style.setProperty('--desk-rx', '0deg');
    scene.value?.style.setProperty('--desk-ry', '0deg');
  };
  onMounted(() => {
    motion = matchMedia('(prefers-reduced-motion: reduce)');
    desktop = matchMedia('(min-width: 1000px) and (min-height: 650px)');
    finePointer = matchMedia('(hover: hover) and (pointer: fine)');
    motion.addEventListener('change', schedule); desktop.addEventListener('change', schedule);
    window.addEventListener('scroll', schedule, { passive: true });
    window.addEventListener('resize', schedule, { passive: true });
    scene.value.addEventListener('pointermove', pointer, { passive: true });
    scene.value.addEventListener('pointerleave', resetPointer, { passive: true });
    observer = new IntersectionObserver(entries => {
      if (entries[0].isIntersecting) { visible.value = true; observer.disconnect(); }
    }, { threshold: .08 });
    observer.observe(scene.value); update();
  });
  onBeforeUnmount(() => {
    cancelAnimationFrame(frame); observer?.disconnect();
    motion?.removeEventListener('change', schedule); desktop?.removeEventListener('change', schedule);
    window.removeEventListener('scroll', schedule); window.removeEventListener('resize', schedule);
    scene.value?.removeEventListener('pointermove', pointer); scene.value?.removeEventListener('pointerleave', resetPointer);
  });
  return { scene, visible };
}
