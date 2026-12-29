export const profileImages = { avatarUrl: '头像', wechatCode: '微信收款码', alipayCode: '支付宝收款码' }

export function sendProfile(profile, id) {
  const data = { ...profile }
  const body = new FormData()
  for (const field of Object.keys(profileImages)) {
    if (!(data[field] instanceof File)) continue
    body.append(field, data[field])
    delete data[field]
  }
  const payload = id == null ? data : { id, data }
  if (Object.keys(profileImages).every(field => !body.has(field))) return payload
  body.append('profile', new Blob([JSON.stringify(payload)], { type: 'application/json' }))
  return body
}
