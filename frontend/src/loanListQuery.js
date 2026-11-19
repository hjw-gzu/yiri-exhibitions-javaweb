export const loanStatuses = [
  'SUBMITTED', 'APPROVED', 'RECEIVED', 'INSTALLED', 'ON_DISPLAY',
  'RETURN_PENDING', 'RETURNED', 'EXCEPTION', 'REJECTED', 'CANCELLED',
];

export function readLoanFilters(query) {
  const page = Number(query.page);
  return {
    keyword: typeof query.keyword === 'string' ? query.keyword.trim().slice(0, 100) : '',
    status: loanStatuses.includes(query.status) ? query.status : '',
    overdue: query.overdue === 'true',
    page: Number.isSafeInteger(page) && page >= 1 && page <= 268435456 ? page : 1,
  };
}

export function loanListQuery({ keyword = '', status = '', overdue = false, page = 1 } = {}) {
  const query = { tab: 'loans' };
  if (keyword.trim()) query.keyword = keyword.trim();
  if (status) query.status = status;
  if (overdue) query.overdue = 'true';
  if (page > 1) query.page = String(page);
  return query;
}
