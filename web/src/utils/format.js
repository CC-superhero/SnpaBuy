let timeZone, display, input

export function setBusinessZone(zone) {
  if (!zone || zone === timeZone) return
  display = new Intl.DateTimeFormat('zh-CN', {
    timeZone: zone, year: 'numeric', month: 'numeric', day: 'numeric',
    hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23'
  })
  input = new Intl.DateTimeFormat('en-GB', {
    timeZone: zone, year: 'numeric', month: '2-digit', day: '2-digit',
    hour: '2-digit', minute: '2-digit', hourCycle: 'h23'
  })
  timeZone = zone
}

setBusinessZone('Asia/Shanghai')

const deviceZone = Intl.DateTimeFormat().resolvedOptions().timeZone
export function usesDeviceZone() {
  return display.resolvedOptions().timeZone === deviceZone
}

export function businessMinute(value = Date.now()) {
  const parts = Object.fromEntries(input.formatToParts(new Date(value)).map(p => [p.type, p.value]))
  return `${parts.year}-${parts.month}-${parts.day}T${parts.hour}:${parts.minute}`
}

export function money(value) {
  return Number(value || 0).toFixed(2)
}

export function dateTime(value) {
  return value == null || value === '' ? '—' : display.format(new Date(value))
}

export function orderTypeName(type) {
  return ({ 1: '限时抢购', 2: '闲置交易', 99: '历史库存' })[type] || '订单'
}

export function displayMoney(value) {
  return Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
