import request from '@/utils/request'

const post = (action, data) => request({ url: '/user/payments/' + action, method: 'post', data, timeout: 10000 })

export const reserve = data => post('reserve', data)
export const status = data => post('status', data)
export const pendingPayments = () => post('pending', {})
export const pay = id => post('pay', { id })
export const cancel = id => post('cancel', { id })
