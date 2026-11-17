import { nextTick, onBeforeUnmount, ref } from 'vue';
import { useRouter } from 'vue-router';
import { request } from './api';
import { offerPublicExhibition } from './publicExhibitionTransfer';

const openingId = ref(null);

export function useExhibitionTravel() {
  const router = useRouter();
  let controller;
  onBeforeUnmount(() => controller?.abort());

  async function arrive(path) {
    await router.push(path);
    await nextTick();
    // Finish the router's queued scroll first. Animation frames are suspended
    // inside a view transition; a task boundary still runs while painting freezes.
    await new Promise(resolve => setTimeout(resolve, 0));
    const page = document.querySelector('.detail-page');
    if (!page) return;
    const header = document.querySelector('.header')?.getBoundingClientRect().height || 100;
    window.scrollTo({ top: page.getBoundingClientRect().top + scrollY - header - 24, behavior: 'instant' });
    (page.querySelector('h1') || page).focus({ preventScroll: true });
  }

  async function openExhibition(event, item) {
    if (!item || event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
    event.preventDefault();
    if (openingId.value !== null) return;
    const path = `/exhibitions/${item.id}`;
    const source = event.currentTarget.querySelector('.art-image') ||
      event.currentTarget.closest('.exhibition-folio')?.querySelector('.folio-page .art-image');
    const animate = event.detail > 0 && source && typeof document.startViewTransition === 'function' &&
      !matchMedia('(prefers-reduced-motion: reduce)').matches;
    openingId.value = item.id;
    try {
      if (!animate) {
        await arrive(path);
        return;
      }
      controller = new AbortController();
      try {
        const data = await request('/public/exhibitions/' + item.id, { signal: controller.signal, timeoutMs: 1800 });
        offerPublicExhibition(item.id, data);
      } catch {
        // Ordinary navigation retains the detail view's loading, retry and error states.
        if (!controller.signal.aborted) await arrive(path);
        return;
      }
      if (!source.isConnected) return;
      source.style.viewTransitionName = 'exhibition-cover';
      document.documentElement.dataset.pageTransition = 'exhibition';
      const transition = document.startViewTransition(() => arrive(path));
      await Promise.allSettled([transition.ready, transition.finished, transition.updateCallbackDone]);
    } catch {
      if (router.currentRoute.value.path !== path) await arrive(path);
    } finally {
      source?.style.removeProperty('view-transition-name');
      delete document.documentElement.dataset.pageTransition;
      openingId.value = null;
    }
  }
  return { openExhibition, openingId };
}
