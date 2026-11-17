import { reactive } from 'vue';

const sessionKey = 'yiri.session.token';
const storage = {
  get() {
    try {
      return sessionStorage.getItem(sessionKey) || '';
    } catch {
      return '';
    }
  },
  put(value) {
    try {
      value ? sessionStorage.setItem(sessionKey, value) : sessionStorage.removeItem(sessionKey);
    } catch {
      /* In-memory session remains available. */
    }
  },
};
export const auth = reactive({ token: storage.get(), user: null, restored: false, error: '' });
const base = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');
export class ApiError extends Error {
  constructor(message, status, code, traceId = '', fields = null) {
    super(message);
    this.status = status;
    this.code = code;
    this.traceId = traceId;
    this.fields = fields;
  }
}
export function clearSession() {
  auth.token = '';
  auth.user = null;
  auth.error = '';
  auth.restored = true;
  storage.put('');
}
export function setSession(data) {
  auth.token = data.accessToken;
  auth.user = data.user;
  auth.restored = true;
  auth.error = '';
  storage.put(data.accessToken);
}
export function mediaUrl(path) {
  if (!path || typeof path !== 'string') return '';
  // Only the application's public media route is accepted, never a server filesystem path.
  if (!/^\/api\/public\/media\/\d+$/.test(path)) return '';
  return base + path;
}
export async function request(
  path,
  { method = 'GET', body, authenticated = false, signal, requestId, timeoutMs = 15000 } = {}
) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  const onAbort = () => controller.abort();
  if (signal) {
    if (signal.aborted) controller.abort();
    else signal.addEventListener('abort', onAbort, { once: true });
  }
  try {
    const headers = { Accept: 'application/json' };
    const multipart = body instanceof FormData;
    if (body !== undefined && !multipart) headers['Content-Type'] = 'application/json';
    if (requestId) headers['X-Request-Id'] = requestId;
    if (authenticated && auth.token) headers.Authorization = 'Bearer ' + auth.token;
    const response = await fetch(base + '/api' + path, {
      method,
      headers,
      body: body === undefined || multipart ? body : JSON.stringify(body),
      signal: controller.signal,
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || !result || result.code !== 'OK') {
      if (response.status === 401 && authenticated) {
        clearSession();
        window.dispatchEvent(new Event('yiri:session-expired'));
      }
      const traceId = response.headers.get('X-Correlation-Id') || '';
      const message = result?.message || (response.status === 404 ? '没有找到这项内容。' : '服务暂时不可用，请稍后再试。');
      throw new ApiError(
        message + (response.status >= 500 && traceId ? ' 排查编号：' + traceId : ''),
        response.status,
        result?.code || 'INVALID_RESPONSE', traceId, result?.data
      );
    }
    return result.data;
  } catch (error) {
    if (error instanceof ApiError) throw error;
    if (error.name === 'AbortError' && signal?.aborted) throw error;
    throw new ApiError(
      error.name === 'AbortError' ? '请求超时，请稍后重试。' : '暂时无法连接服务，请稍后重试。',
      0,
      'NETWORK_ERROR'
    );
  } finally {
    clearTimeout(timer);
    signal?.removeEventListener('abort', onAbort);
  }
}
let restoring;
export async function restoreSession(force = false) {
  if (!auth.token) {
    auth.restored = true;
    return;
  }
  if (auth.restored && !force) return;
  if (restoring) return restoring;
  restoring = request('/auth/me', { authenticated: true })
    .then((user) => {
      auth.user = user;
      auth.error = '';
      auth.restored = true;
    })
    .catch((error) => {
      auth.error = error.message;
      auth.restored = true;
    })
    .finally(() => {
      restoring = null;
    });
  return restoring;
}
export const roles = {
  PROVIDER: '作品提供者',
  CURATOR: '策展人',
  STAFF: '现场工作人员',
  ADMIN: '管理员',
};
export const statuses = {
  DRAFT: '草稿',
  COLLECTING: '筹备中',
  READY: '待开展',
  ON_DISPLAY: '展出中',
  DISMANTLING: '撤展中',
  ENDED: '已结束',
  CANCELLED: '已取消',
  SUBMITTED: '待确认',
  APPROVED: '已批准',
  RECEIVED: '已接收',
  INSTALLED: '已布展',
  RETURN_PENDING: '待归还',
  RETURNED: '已归还',
  REJECTED: '已拒绝',
  EXCEPTION: '异常处理中',
};
export const dateLabel = (value) => (value ? value.replaceAll('-', '.') : '日期待定');
export const dateRange = (start, end) => `${dateLabel(start)} — ${dateLabel(end)}`;
