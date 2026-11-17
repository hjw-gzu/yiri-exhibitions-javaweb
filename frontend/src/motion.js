// One passive scroll observer; no animation loop runs while the page is idle.
export function installMotion() {
  const root = document.documentElement;
  let frame = 0;
  const update = () => {
    frame = 0;
    const length = root.scrollHeight - window.innerHeight;
    root.style.setProperty('--reading-progress', length > 0 ? Math.min(1, Math.max(0, window.scrollY / length)) : 0);
    root.classList.toggle('page-scrolled', window.scrollY > 24);
  };
  const schedule = () => {
    if (!frame && !document.hidden) frame = requestAnimationFrame(update);
  };
  const pointer = () => { root.dataset.inputMode = 'pointer'; };
  const keyboard = (event) => {
    if (['Tab', 'Enter', ' ', 'ArrowLeft', 'ArrowRight', 'Escape'].includes(event.key)) root.dataset.inputMode = 'keyboard';
  };
  window.addEventListener('scroll', schedule, { passive: true });
  window.addEventListener('resize', schedule, { passive: true });
  window.addEventListener('pointerdown', pointer, { passive: true });
  window.addEventListener('keydown', keyboard);
  document.addEventListener('visibilitychange', schedule);
  const observer = new ResizeObserver(schedule);
  observer.observe(document.body);
  update();
  return () => {
    cancelAnimationFrame(frame); observer.disconnect();
    window.removeEventListener('scroll', schedule); window.removeEventListener('resize', schedule);
    window.removeEventListener('pointerdown', pointer); window.removeEventListener('keydown', keyboard);
    document.removeEventListener('visibilitychange', schedule);
  };
}
