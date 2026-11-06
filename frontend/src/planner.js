export function fixed(object) {
  return !object || object.installed || !['APPROVED', 'RECEIVED'].includes(object.status);
}
export function normalizeItems(items) {
  return items
    .map(({ loanId, slotId, labelText }) => ({
      loanId: String(loanId),
      slotId: String(slotId),
      labelText: labelText || '',
    }))
    .sort((a, b) => a.loanId.localeCompare(b.loanId, 'en', { numeric: true }));
}
export function sameItems(a, b) {
  return JSON.stringify(normalizeItems(a)) === JSON.stringify(normalizeItems(b));
}
export function placementIssue(object, option, draft) {
  if (!object) return '先选择一件待安排的实物。';
  if (fixed(object)) return '该实物当前不能移动，请先处理安装或异常记录。';
  const slot = option.slot;
  if (!slot.enabled || !option.available) return '该展位已停用，或在本展借期内被其他展览占用。';
  if (
    draft.some(
      (i) => String(i.slotId) === String(slot.id) && String(i.loanId) !== String(object.loanId)
    )
  )
    return '本方案中已有另一件实物占用该展位。';
  if (object.displayMethod !== slot.displayMethod)
    return '展示方式不匹配，请选择适用的墙面或画架。';
  if (object.widthMm > slot.maxWidthMm || object.heightMm > slot.maxHeightMm)
    return '实物尺寸超过展位上限。';
  return '';
}
export function replaceAssignment(draft, object, slotId) {
  const old = draft.find((i) => i.loanId === String(object.loanId));
  return normalizeItems([
    ...draft.filter((i) => i !== old),
    { loanId: object.loanId, slotId, labelText: old?.labelText ?? object.title },
  ]);
}
export function differences(a, b) {
  const left = normalizeItems(a),
    right = normalizeItems(b);
  return [...new Set([...left, ...right].map((i) => i.loanId))].flatMap((loanId) => {
    const before = left.find((i) => i.loanId === loanId),
      after = right.find((i) => i.loanId === loanId);
    return JSON.stringify(before) === JSON.stringify(after) ? [] : [{ loanId, before, after }];
  });
}
