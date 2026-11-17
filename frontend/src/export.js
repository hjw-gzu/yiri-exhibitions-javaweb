import { statuses } from './api';

// Quoted cells preserve punctuation; prefix formula-like text before opening in a spreadsheet.
function cell(value) {
  let text = String(value ?? '');
  if (/^[\s\uFEFF]*[=+@-]/u.test(text) || /^[\t\r\n]/u.test(text)) text = "'" + text;
  return '"' + text.replaceAll('"', '""') + '"';
}
export function downloadLoanPage(rows, title, page) {
  const data = [
    ['借展单号', '展览', '作品', '实物编号', '提供者', '状态', '入场日期', '归还期限'],
    ...rows.map(row => [row.orderNo, title, row.artworkTitle, row.exhibitCode, row.providerName,
      statuses[row.status] || row.status, row.entryDate, row.returnDueDate]),
  ];
  const blob = new Blob(['\uFEFF' + data.map(row => row.map(cell).join(',')).join('\r\n')], { type: 'text/csv;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `借展记录-第${page}页.csv`;
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
