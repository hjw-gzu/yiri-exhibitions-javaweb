// One observer per app. Keep focus and reduced-motion paths immediately visible.
let observer;
const revealNow = el => {
  el.removeAttribute('data-waiting');
  observer?.unobserve(el);
  el.removeEventListener('focusin', onFocus);
};
function onFocus(e) { revealNow(e.currentTarget); }
export const reveal = {
  mounted(el, { value }) {
    if (!window.IntersectionObserver || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    observer ??= new IntersectionObserver(entries => {
      for (const entry of entries) if (entry.isIntersecting) revealNow(entry.target);
    }, { rootMargin: '0px 0px 32px' });
    el.style.setProperty('--delay', (Number(value) || 0) * 70 + 'ms');
    el.setAttribute('data-waiting', '');
    el.addEventListener('focusin', onFocus);
    observer.observe(el);
  },
  unmounted: revealNow,
};
