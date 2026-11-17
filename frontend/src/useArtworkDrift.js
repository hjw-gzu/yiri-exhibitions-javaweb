import { nextTick, onBeforeUnmount, onMounted, watch } from 'vue';

// Only visible catalogue images participate; the text and all hit areas stay still.
export function useArtworkDrift(root, records) {
  let observer, preference, frame = 0, disposed = false;
  const visible = new Set();
  const update = () => {
    frame = 0;
    for (const image of visible) {
      const box = image.getBoundingClientRect();
      const distance = ((innerHeight / 2 - box.top - box.height / 2) / (innerHeight + box.height)) * 72;
      image.style.setProperty('--art-drift', preference.matches ? '0px' : `${Math.max(-32, Math.min(32, distance)).toFixed(2)}px`);
    }
  };
  const schedule = () => { if (!frame && !document.hidden) frame = requestAnimationFrame(update); };
  const observe = async () => {
    await nextTick();
    if (!observer || disposed) return;
    observer.disconnect(); visible.clear();
    root.value?.querySelectorAll('.exhibition-image').forEach(image => observer.observe(image));
    schedule();
  };
  watch(records, observe, { flush: 'post' });
  onMounted(() => {
    preference = matchMedia('(prefers-reduced-motion: reduce)');
    observer = new IntersectionObserver(entries => {
      entries.forEach(entry => entry.isIntersecting ? visible.add(entry.target) : visible.delete(entry.target)); schedule();
    }, { rootMargin: '80px' });
    preference.addEventListener('change', schedule);
    window.addEventListener('scroll', schedule, { passive: true });
    window.addEventListener('resize', schedule, { passive: true });
    observe();
  });
  onBeforeUnmount(() => {
    disposed = true;
    cancelAnimationFrame(frame); observer?.disconnect(); visible.clear();
    preference?.removeEventListener('change', schedule);
    window.removeEventListener('scroll', schedule); window.removeEventListener('resize', schedule);
  });
}
