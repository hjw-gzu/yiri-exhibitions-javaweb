import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';

export function useFolioPlayback(index, count, advance) {
  const playbackRoot = ref(null), enabled = ref(true), hovered = ref(false), focused = ref(false);
  const visible = ref(false), hidden = ref(false), allowed = ref(false);
  const running = computed(() => enabled.value && allowed.value && visible.value &&
    !hidden.value && !hovered.value && !focused.value && count.value > 1);
  let timer, observer, preference;
  const cancel = () => clearTimeout(timer);
  const queue = () => {
    cancel();
    if (running.value) timer = setTimeout(advance, 6000);
  };
  const visibility = () => { hidden.value = document.hidden; };
  const motion = () => { allowed.value = !preference.matches; };
  watch([running, index], queue);
  onMounted(() => {
    preference = matchMedia('(prefers-reduced-motion: reduce)');
    preference.addEventListener('change', motion); motion(); visibility();
    document.addEventListener('visibilitychange', visibility);
    observer = new IntersectionObserver(entries => { visible.value = entries[0].intersectionRatio >= .35; }, { threshold: [0, .35] });
    observer.observe(playbackRoot.value);
  });
  onBeforeUnmount(() => {
    cancel(); observer?.disconnect(); preference?.removeEventListener('change', motion);
    document.removeEventListener('visibilitychange', visibility);
  });
  return { playbackRoot, enabled, hovered, focused, running, allowed };
}
