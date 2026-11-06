import { ref } from 'vue';
import { request } from './api';
export const read = (path) => request(path, { authenticated: true });
export const change = (path, body, method = 'POST') =>
  request(path, { method, body, authenticated: true, requestId: crypto.randomUUID() });
export async function upload(file, purpose) {
  if (!file) return null;
  const data = new FormData();
  data.set('file', file);
  data.set('intendedPurpose', purpose);
  return (await change('/files', data)).id;
}
export async function records(path) {
  const result = [];
  let page = 1;
  while (true) {
    const response = await read(
      path + (path.includes('?') ? '&' : '?') + 'pageSize=100&page=' + page
    );
    result.push(...response.records);
    if (result.length >= response.total || !response.records.length) return result;
    page++;
  }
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
