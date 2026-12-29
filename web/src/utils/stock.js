export function stockLabel(item) {
  if (item.status !== 2) return '在库'
  if (!item.online) return '下架待结算'
  return item.quantity === 0 ? '全部预占' : '闲置在售'
}
