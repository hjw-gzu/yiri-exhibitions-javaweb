import { ref } from 'vue';
import { request } from './api';
export const read = (path, signal) => request(path, { authenticated: true, signal });
export const change = (path, body, method = 'POST') =>
  request(path, { method, body, authenticated: true, requestId: crypto.randomUUID() });
export async function upload(file, purpose) {
  if (!file) return null;
  const data = new FormData();
  data.set('file', file);
  data.set('intendedPurpose', purpose);
  return (await change('/files', data)).id;
}
export function readPage(path, page = 1, pageSize = 10, filters = {}, signal) {
  const [pathname, existing = ''] = path.split('?');
  const query = new URLSearchParams(existing);
  query.set('page', page); query.set('pageSize', pageSize);
  Object.entries(filters).forEach(([key, value]) => {
    if (value !== '' && value !== undefined && value !== null) query.set(key, value);
  });
  return read(pathname + '?' + query, signal);
}
export function useOperation() {
  const busy = ref(false),
    error = ref(''),
    message = ref('');
  async function execute(fn) {
    if (busy.value) return;
    busy.value = true;
    error.value = '';
    message.value = '';
    try {
      await fn();
    } catch (e) {
      error.value = e.message;
    } finally {
      busy.value = false;
    }
  }
  return { busy, error, message, execute };
}
export function chinaDate() {
  return new Date(Date.now() + 8 * 3600000).toISOString().slice(0, 10);
}
