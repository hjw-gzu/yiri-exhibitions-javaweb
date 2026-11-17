// Transfer one public response to the destination view, once, during navigation.
// This is deliberately separate from authenticated business data.
let transfer;
export function offerPublicExhibition(id, data) {
  transfer = { id: String(id), data, expires: Date.now() + 20000 };
}
export function takePublicExhibition(id) {
  const current = transfer;
  transfer = undefined;
  return current?.id === String(id) && current.expires > Date.now() ? current.data : null;
}
