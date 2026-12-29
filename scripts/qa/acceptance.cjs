// 在单独的构建目录执行；每次生成独立的本地测试库，不接入预览环境。
const { chromium } = require('playwright-core')
const fs = require('node:fs')
const path = require('node:path')
const { randomBytes } = require('node:crypto')
const { spawn, execFileSync } = require('node:child_process')
const { once } = require('node:events')
const assert = require('node:assert/strict')
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
const dir = fs.mkdtempSync(path.resolve('run-'))
const jar = path.resolve('target/snapbuy-server-1.0.0.jar')
const dist = path.resolve('dist')
const key = randomBytes(32).toString('base64')
const portal = path.resolve(__dirname, '../curl-demo/smoke.ps1')
const env = { ...process.env, SNAPBUY_DATA_KEY: key, SNAPBUY_UPLOAD_DIR: 'uploads', SNAPBUY_SMS_MODE: 'local',
  SPRING_DATASOURCE_URL: 'jdbc:h2:file:./qa;MODE=MySQL;DB_CLOSE_ON_EXIT=FALSE' }
let base, service
async function start() {
  service = spawn('java', ['-jar', jar, '--server.address=127.0.0.1', '--server.port=0',
    '--spring.web.resources.static-locations=' + require('node:url').pathToFileURL(dist + path.sep).href],
    { cwd: dir, env, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] })
  let log = ''
  service.stdout.on('data', part => { log += part })
  service.stderr.on('data', part => { log += part })
  for (let i = 0; i < 180; i++) {
    if (service.exitCode !== null) break
    const port = log.match(/Tomcat started on port (\d+)/)?.[1]
    if (port) {
      base = 'http://127.0.0.1:' + port
      const r = await fetch(base + '/api/products',{method:'POST'})
      if (r.ok && (await r.json()).data.length) return
    }
    await sleep(400)
  }
  throw Error('服务启动失败：' + log.split('\n').filter(l => l.includes('ERROR')).slice(-2).join(' '))
}
async function stop() {
  if (!service || service.exitCode !== null || service.signalCode) return
  const ended = once(service, 'exit')
  service.kill()
  await ended
}
let fails = 0
const rows = []
const tokens = new WeakMap()
function check(cond, id, actual) {
  rows.push({id, result: cond ? 'PASS':'FAIL', actual:actual ?? ''})
  console.log(cond ? 'PASS':'FAIL', id, actual ?? '')
  if (!cond) fails++
  fs.writeFileSync(path.join(dir,'checks.json'), JSON.stringify(rows,null,2))
}
const imageRequest=url=>fetch(base+'/api/images',{method:'POST',headers:{'Content-Type':'application/json'},
  body:JSON.stringify({filename:url.split('/').pop()})})
async function call(p,api,body={},fail=false) {
  const headers = { 'Content-Type':'application/json' }
  if (tokens.has(p)) headers.Authorization = 'Bearer ' + tokens.get(p)
  const resp = await fetch(base+'/api'+api,{headers,method:'POST',body:JSON.stringify(body)})
  const r = await resp.json()
  if (fail) {
    if (resp.status >= 500) throw Error(api+' HTTP '+resp.status)
    return resp.ok ? '' : r.message
  }
  if (!resp.ok || r.code!==0) throw Error(api+': '+r.message)
  return r.data
}
const when = (p,url,fn,id) => Promise.all([p.waitForResponse(r=>r.url().endsWith('/api'+url)
    && r.request().method()==='POST' && (id==null || r.request().postDataJSON().id===id)),fn()])
  .then(([r])=>r.json()).then(r=>{
    if(r.code!==0) throw Error(r.message)
    if (r.data?.token) tokens.set(p,r.data.token)
    return r.data
  })
const shot = (p,name) => p.screenshot({path:path.join(dir,name+'.png'),fullPage:true})
const btn=(p,name)=>p.getByRole('button',{name,exact:true})
const row=(p,txt)=>p.locator('tbody tr').filter({hasText:txt})
const field=(p,txt)=>p.locator('.field-wrap').filter({hasText:txt}).locator('input')
async function main(b){
 const pages=await Promise.all([1,2,3].map(()=>b.newPage({viewport:{width:1536,height:980}})))
 const [ad,a,u]=pages
 for(const p of pages){await p.route('**/*',r=>r.request().isNavigationRequest()?r.fulfill({path:path.join(dist,'index.html'),contentType:'text/html'}):r.continue());p.setDefaultTimeout(10000);p.on('pageerror',e=>check(false,'pageerror',e.message))}
 const tag=String(Date.now()).slice(-6)
 const phone='1561'+tag+'1',other='1561'+tag+'2',name='流程商品'+tag
 const go=(p,route)=>p.goto(base+route)
 const checkout=async(p,productId)=>{
   await p.evaluate(id=>history.pushState({productId:id},'', '/user/checkout'),productId)
   await p.reload()
 }
 await go(ad,'/login')
 await ad.getByPlaceholder('请输入手机号').fill('13800000000')
 await ad.getByPlaceholder('请输入密码').fill('SnapBuy@123')
 await when(ad,'/auth/login',()=>ad.locator('button[type=submit]').click())
 await ad.waitForURL('**/admin')
 async function reg(p,num,invite){
  await go(p,'/register')
  for(const [key,v] of Object.entries({'手机号':num,'验证码':'123456','密码':'test123','昵称':'同名测试','邀请码':invite}))await field(p,key).fill(v)
  const r=await when(p,'/auth/register',()=>p.locator('button[type=submit]').click())
  await p.waitForURL('**/user')
  return r.user
 }
 const A=await reg(a,other,'SNAPADMIN'),U=await reg(u,phone,A.inviteCode)
 check(A.id!==U.id&&U.inviterId===A.id&&A.inviteCode!==U.inviteCode,'R01 重复昵称+两级邀请')
 const admin=(path,...args)=>call(ad,path,...args)
 const cfg={purchasePointsPerYuan:10,invitePointsPerYuan:0.01,couponAmount:68}
 await admin('/admin/settings/update',cfg)
 await go(ad,'/admin?tab=users')
 await field(ad,'手机号').fill(phone.slice(0,-1))
 await btn(ad,'查询').click()
 const usr=row(ad,phone)
 await btn(row(ad,other),'下级成员').click()
 await ad.locator('.admin-invited').getByText(phone,{exact:false}).waitFor()
 await btn(ad,'返回用户列表').click()
 await btn(usr,'发积分').click()
 await when(ad,'/admin/users/points',()=>btn(ad,'发放积分').click(),U.id)
 await btn(usr,'发优惠券').click()
 const amount=field(ad,'优惠券面额')
 check(await amount.inputValue()==='68','R02 默认发券面额',await amount.inputValue())
 await amount.fill('50')
 const coupon=await when(ad,'/admin/users/coupons',()=>btn(ad,'发放优惠券').click(),U.id)
 await u.locator('nav a[href="/user/assets"]').click()
 await u.locator('.coupon-card').waitFor()
 check(await u.locator('.asset-hero strong').innerText()==='100','R03 发放后积分余额',await u.locator('.asset-hero strong').innerText())
 await go(ad,'/admin?tab=products')
 await btn(ad,'发布商品').click()
 await ad.getByPlaceholder('例如：轻盈降噪耳机').fill(name)
 await ad.locator('input[type=file]').setInputFiles({name:'demo.png',mimeType:'image/png',buffer:Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=','base64')})
 await field(ad,'抢购价').fill('1200.05')
 await field(ad,'发布数量').fill('1')
 const product=await when(ad,'/admin/products/create',()=>btn(ad,'确认发布').click())
 check((await imageRequest(product.imageUrl)).ok,'R04 发布图片可访问')
 const ti=Date.now()+5500
 const local=t=>new Date(t-new Date().getTimezoneOffset()*60000).toISOString().slice(0,-1)
 const form={...product,quantity:1,saleStartAt:local(ti)}
 const ap={id:product.id}
 await admin('/admin/products/update',{...ap,data:form})
 const buy='/user/products/purchase'
 const order={requestId:'test'+tag,pointsToUse:100,couponId:coupon.id}
 check((await call(u,buy,{...ap,data:order},true)).includes('尚未开始'),'R05 提前抢购拦截')
 await go(u,'/user/products')
 const card=u.locator('article').filter({hasText:name})
 await card.getByRole('button',{name:'即将开抢'}).waitFor()
 await sleep(Math.max(0,ti-Date.now()+1900))
 const active=await card.getByText('立即抢购',{exact:false}).isVisible()
 check(active,'R06 跨开抢时间自动开放',await card.locator('.product-badge').innerText())
 if(!active)await u.reload()
 await card.locator('a').click()
 await field(u,'使用积分').fill('100')
 await u.locator('.pro-select-field button').first().click()
 await u.getByText('¥50.00 抵扣券',{exact:true}).click()
 const reward=await u.locator('.summary-row').filter({hasText:'成交后'}).innerText()
 check(reward.includes('11400.5')||reward.includes('11,400.5'),'R07 预估奖励',reward)
 const receipt=await when(u,buy,()=>btn(u,'模拟支付并确认抢购').click())
 await u.getByText('抢购成功，商品已经入库').waitFor()
 check(receipt.simulatedPayable===1140.05&&receipt.pointsBalance===11400.5&&(await admin('/admin/users/detail',{id:A.id})).points===11.40,'R08 应付、奖励、邀请积分',receipt.simulatedPayable)
 check((await call(u,'/user/coupons'))[0].used&&(await call(u,'/user/points')).length===3,'R09 核销及流水')
 await shot(u,'R08')
 await u.locator('.success-actions a').first().click()
 await row(u,name).waitFor()
 check((await call(a,buy,{...ap,data:{requestId:'another'}},true)).includes('售罄'),'R10 售罄拦截')
 await go(ad,'/admin?tab=users')
 await field(ad,'手机号').fill(phone)
 await btn(ad,'查询').click()
 await btn(usr,'详情 / 库存').click()
 await btn(ad,'调整数量').click()
 await field(ad,'新数量').fill('3')
 await when(ad,'/admin/inventory/quantity',()=>btn(ad.locator('.action-form'),'调整数量').click(),receipt.inventoryId)
 const stockQuantity=ad.locator('dialog table[aria-label="用户库存"] tbody td:nth-child(4)')
 await stockQuantity.getByText('3',{exact:true}).waitFor()
 await btn(ad,'转移').click()
 await field(ad,'接收用户').fill(String(A.id))
 await field(ad,'转移数量').fill('2')
 await when(ad,'/admin/inventory/transfer',()=>btn(ad,'转移库存').click(),receipt.inventoryId)
 await stockQuantity.getByText('1',{exact:true}).waitFor()
 const moved=(await call(a,'/user/warehouse'))[0]
 check(moved.quantity===2&&(await call(u,'/user/warehouse'))[0].quantity===1,'R11 部分转移库存守恒')
 const msgs=await call(a,'/user/messages')
 check(msgs[0].title==='收到库存'&&(await call(u,'/user/messages'))[0].title==='库存已转出','R12 转移通知双方')
 await go(a,'/user/messages')
 await when(a,'/user/messages/read',()=>btn(a,'标为已读').click())
 check((await call(a,'/user/messages'))[0].read,'R13 站内信已读')
 await when(ad,'/admin/inventory/list',()=>btn(ad,'强制上架').click(),receipt.inventoryId)
 await go(a,'/user/market')
 await a.locator('article').filter({hasText:name}).locator('a').click()
 await when(a,'/market/buy',()=>btn(a,'确认模拟购买').click())
 await a.getByText('购买确认完成').waitFor()
 await shot(a,'R14')
 check((await call(u,'/user/messages'))[0].title==='上架商品已售出'&&(await call(a,'/user/warehouse')).length===2,'R14 闲置购买和通知')
 const mi=moved.id
 const same=await admin('/admin/inventory/transfer',{id:mi,data:{targetUserId:A.id,quantity:1}},true)
 check(!!same,'R15 不可向本人转库存',same||'成功转入本人')
 const before=(await admin('/admin/dashboard')).inventoryItems
 await admin('/admin/inventory/delete',{id:mi})
 const removed=(await admin('/admin/users/inventory',{id:A.id})).find(i=>i.id===moved.id)
 const after=(await admin('/admin/dashboard')).inventoryItems
 check(!removed&&after===before-1,'R16 删除后库存统计和列表',JSON.stringify([removed?.status,before,after]))
 check(!!(await admin('/admin/inventory/quantity',{id:mi,data:{quantity:5}},true)),'R17 不可修改已移除库存')
 await admin('/admin/users/ban',{id:U.id})
 const newReq={phone:'1561'+tag+'3',nickname:'新增',verificationCode:'123456',password:'test123',inviteCode:U.inviteCode}
 check((await admin('/auth/register',newReq,true)).includes('封禁'),'R18 封禁邀请码')
 await admin('/admin/users/activate',{id:U.id})
 const acc=await admin('/auth/register',newReq)
 await admin('/admin/users/delete',{id:acc.user.id})
 check(!!(await admin('/auth/login',newReq,true))&&(await admin('/admin/users/detail',{id:acc.user.id})).deleted,'R19 注销停用')
 check((await admin('/admin/operations')).some(l=>l.action==='转移库存'),'R20 操作记录')
 const second=await admin('/admin/products/create',{...form,price:1000,name:'门槛商品'+tag})
 await admin('/admin/users/coupons',{id:U.id,data:{amount:20}})
 await checkout(u,second.id)
 await u.locator('.pro-select-field button').first().click()
 check(!await u.getByText('¥20.00 抵扣券',{exact:true}).isVisible(),'R21 1000元不允许选券')
 await field(u,'使用积分').fill('11000')
 check(await btn(u,'模拟支付并确认抢购').isDisabled(),'R22 超额积分应禁止提交')
 await admin('/admin/settings/update',{...cfg,purchasePointsPerYuan:20})
 const dis=await call(u,'/user/products/purchase',{id:second.id,data:{requestId:tag+'2',pointsToUse:100}})
 check(dis.discount===10,'R23 奖励比例改变不应改变抵扣比例',dis.discount)
 await admin('/admin/settings/update',cfg)
 await admin('/admin/products/online',{...ap,data:false})
 check(!(await call(u,'/products')).some(x=>x.id===product.id),'R24 下架隐藏')
 const third=await admin('/admin/products/create',{...form,name:'待删商品'})
 await admin('/admin/products/delete',{id:third.id})
 check(!(await admin('/admin/products')).some(x=>x.id===third.id),'R25 未成交商品删除')
 await go(u,'/user/profile')
 await u.locator('input[disabled]').waitFor()
 await field(u,'收货地址').fill('测试地址')
 await when(u,'/user/profile/update',()=>btn(u,'保存资料').click())
 check((await admin('/admin/users/detail',{id:U.id})).address==='测试地址','R26 用户保存个人资料')
 const x=await admin('/admin/products/create',{...form,price:80,quantity:4,name:'重试商品'+tag})
 const url='/user/products/purchase'
 await checkout(u,x.id)
 const submit=btn(u,'模拟支付并确认抢购')
 await submit.waitFor()
 await u.route('**/api'+url,async r=>{const res=await r.fetch();assert.equal(res.status(),200);await r.abort('failed')},{times:1})
 await submit.click()
 await u.getByText('Failed to fetch').waitFor()
 await when(u,url,()=>submit.click())
 check((await call(u,'/products/detail',{id:x.id})).remainingQuantity===3,'R27 丢失响应重试只入库一次',(await call(u,'/products/detail',{id:x.id})).remainingQuantity)
 await checkout(u,x.id)
 await submit.waitFor()
 await admin('/admin/products/update',{id:x.id,data:{...form,price:99,quantity:4,name:x.name}})
 const resp=u.waitForResponse(r=>r.url().endsWith('/api'+url))
 await submit.click()
 const result=await (await resp).json()
 check(result.code!==0&&result.message.includes('价格已变化')&&(await call(u,'/products/detail',{id:x.id})).remainingQuantity===3,'R28 改价后须重新确认',result.data?.simulatedPayable??result.message)
 await shot(u,'R28')
 await u.reload()
 const changed=await when(u,url,()=>submit.click())
 check(changed.simulatedPayable===99,'R29 重新确认新售价',changed.simulatedPayable)
 await go(a,'/user/assets')
 await a.locator('.ledger-amount').first().waitFor()
 check((await a.locator('.asset-hero strong').innerText()).replaceAll(',','')==String((await admin('/admin/users/detail',{id:A.id})).points),'R30 邀请奖励余额同步')
 const newItem=changed.inventoryId
 await admin('/admin/inventory/list',{id:newItem})
 await admin('/admin/inventory/unlist',{id:newItem})
 check(!(await call(a,'/market')).some(i=>i.id===changed.inventoryId),'R31 强制下架')
 await admin('/admin/inventory/transfer',{id:newItem,data:{targetUserId:A.id}})
 check((await call(a,'/user/warehouse')).some(i=>i.id===changed.inventoryId)&&!(await call(u,'/user/warehouse')).some(i=>i.id===changed.inventoryId),'R32 整条库存转移')
 await admin('/admin/inventory/quantity',{id:newItem,data:{quantity:0}})
 check(!(await admin('/admin/users/inventory',{id:A.id})).some(i=>i.id===changed.inventoryId),'R33 调零移除')


 // 账号状态及基本校验
 const bad = {...newReq,phone:'1561'+tag+'4'}
 for (const [id,change,reason] of [
   ['A01 验证码错误',{verificationCode:'000000'},'验证码'],
   ['A02 非汉字昵称',{nickname:'name'},'昵称'],
   ['A03 无效邀请码',{inviteCode:'NONE0'},'邀请码不存在'],
   ['A04 手机号重复',{phone},'已注册'],
 ]) {
   const msg=await admin('/auth/register',{...bad,...change},true)
   check(msg.includes(reason)&&!(await admin('/admin/users',{phone:bad.phone})).length,id,msg)
 }
 const member=await admin('/auth/register',bad)
 const p={}, uid=member.user.id
 await admin('/admin/users/update',{id:uid,data:{nickname:'边界用户',address:'测试街道'}})
 check((await admin('/admin/users/detail',{id:uid})).address==='测试街道','A05 管理员编辑资料')
 await admin('/admin/users/ban',{id:uid})
 check((await call(null,'/auth/login',bad,true)).includes('封禁'),'A06 封禁登录')
 await admin('/admin/users/activate',{id:uid})
 const on=await call(null,'/auth/login',bad)
 tokens.set(p,on.token)
 check(on.user.id===member.user.id&&on.user.nickname==='边界用户','A07 恢复登录')
 const item=(price,quantity=1)=>admin('/admin/products/create',{...form,name:'边界'+price,price,quantity})
 const orderFor=(who,it,opts={},fail=false)=>call(who,'/user/products/purchase',
   {id:it.id,data:{requestId:randomBytes(8).toString('hex'),expectedPrice:it.price,...opts}},fail)
 const left=async it=>(await call(null,'/products/detail',{id:it.id})).remainingQuantity
 const stock=who=>call(who,'/user/warehouse')
 const points=who=>call(who,'/user/points')
 const me=who=>call(who,'/user/profile')
 const ticket=await admin('/admin/users/coupons',{id:uid,data:{amount:20}})
 const withCoupon={couponId:ticket.id}
 for(const price of [999.99,1000]){
   const it=await item(price)
   const msg=await orderFor(p,it,withCoupon,true)
   check(msg.includes('超过 1000')&&await left(it)===1&&!(await call(p,'/user/coupons'))[0].used,
     (price===1000?'F02 ':'F01 ')+price+' 元用券',msg)
 }
 const high=await item(1000.01,2)
 const paid=await orderFor(p,high,withCoupon)
 check(paid.simulatedPayable===980.01&&paid.pointsBalance===9800.1,'F03 过门槛用券',paid.simulatedPayable)
 check((await orderFor(p,high,withCoupon,true)).includes('不可用'),'F04 券不能复用')
 check(await left(high)===1&&(await stock(p)).length===1&&(await points(p)).length===1,'F05 只入库记账一次')
 const low=await item(10)
 for(const [id,n,msg] of [['F06 余额不足',10000,'不足'],['F07 超金额',101,'超过']]){
   const result=await orderFor(p,low,{pointsToUse:n},true)
   check(result.includes(msg)&&await left(low)===1&&(await me(p)).points===9800.1&&(await points(p)).length===1,id,result)
 }
 const zero=await orderFor(p,low,{pointsToUse:100})
 check(zero.simulatedPayable===0&&zero.pointsBalance===9700.1&&await left(low)===0,'F08 全额抵扣',zero.pointsBalance)
 // 两个独立买家抢一件；同一订单并发提交
 const last=await item(33)
 const beforeP=(await me(p)).points, beforeA=(await me(a)).points
 const pair=await Promise.allSettled([orderFor(p,last),orderFor(a,last)])
 const won=pair.findIndex(r=>r.status==='fulfilled')
 const num=async(who,it)=>(await stock(who)).filter(x=>x.productId===it.id).length
 check(won>=0&&pair[1-won].reason?.message.includes('售罄')&&await left(last)===0&&
   await num(p,last)+await num(a,last)===1&&(await me(p)).points===beforeP+(won===0?330:0)&&
   (await me(a)).points===beforeA+(won===1?330:0),'C01 并发争抢末件',pair.map(r=>r.status))
 const duplicate=await item(35,3), req={requestId:'dup'+tag}
 const initial=(await me(p)).points, entries=(await points(p)).length
 const both=await Promise.allSettled([orderFor(p,duplicate,req),orderFor(p,duplicate,req)])
 check(both.every(r=>r.status==='fulfilled')&&both[0].value.inventoryId===both[1].value.inventoryId&&
   await left(duplicate)===2&&await num(p,duplicate)===1&&(await points(p)).length===entries+1&&
   (await me(p)).points===initial+350,'C02 同编号并发只成交一次',both.map(x=>x.value?.inventoryId??x.reason.message))
 const listing=paid.inventoryId
 await admin('/admin/inventory/list',{id:listing})
 const quote=await call(a,'/market/detail',{id:paid.inventoryId})
 await admin('/admin/inventory/unlist',{id:listing})
 const rejected=await call(a,'/market/buy',{id:paid.inventoryId,data:{expectedUpdatedAt:quote.updatedAt}},true)
 check(/变化|不在售/.test(rejected)&&await num(p,high)===1&&await num(a,high)===0,'C03 下架后原报价失效',rejected)

 // 验证列表查询时机与移动端交互
 for(const [tab,first,second] of [['users','U01','U02'],['products','U03','U04']]){
   const isUser=tab==='users', pathName='/api/admin/'+tab
   await go(ad,'/admin?tab='+tab)
   await ad.locator('tbody .data-actions').first().waitFor()
   const requests=[]
   const observe=r=>{ if(new URL(r.url()).pathname===pathName) requests.push(r.method()) }
   ad.on('request',observe)
   const input=field(ad,isUser?'昵称':'商品名称')
   await input.fill('草稿')
   await sleep(450)
   await btn(ad,'重置').click()
   await sleep(450)
   check(requests.length===0&&await input.inputValue()==='',first+' 输入、重置不发请求 '+tab,requests.length)
   await input.fill(isUser?'同名测试':name)
   if(isUser)await field(ad,'手机号').fill(phone)
   await when(ad,isUser?'/admin/users':'/admin/products',()=>btn(ad,'查询').click())
   await ad.locator('.data-list-wrap[aria-busy=false]').waitFor()
   check(requests.length===1&&await ad.locator('tbody tr').count()===1&&await row(ad,isUser?phone:name).count()===1,
     second+' 点击查询且只返回对应行 '+tab,requests.length)
   ad.off('request',observe)
 }
 await go(u,'/user/warehouse')
 await u.locator('tbody .data-actions').first().waitFor()
 check(!await u.locator('a[href="/admin"]').count()&&!await u.getByRole('button',{name:/上架|发布商品/}).count(),'U05 普通用户仓库入口')
 await u.setViewportSize({width:390,height:844})
 await u.locator('.account-menu button').first().click()
 await u.locator('.account-menu a[href="/user/profile"]').click()
 await u.locator('input[disabled]').waitFor()
 await btn(u,'← 返回').click()
 await u.waitForURL('**/user/warehouse')
 check(u.url().endsWith('/user/warehouse'),'U06 手机资料返回仓库')
 await go(ad,'/admin?tab=users')
 await ad.setViewportSize({width:390,height:844})
 await ad.locator('tbody .data-actions').first().waitFor()
 await shot(ad,'U07')
 const box=await ad.locator('.admin-panel-toolbar').evaluate(el=>[el.clientWidth,el.scrollWidth,el.getBoundingClientRect().right,innerWidth])
 check(box[1]<=box[0]+1&&box[2]<=box[3]+1,'U07 手机搜索区域不溢出',box)
 await ad.setViewportSize({width:1536,height:980})
 await go(ad,'/admin?tab=logs')
 await ad.locator('tbody .data-actions').first().waitFor()
 await btn(ad.locator('tbody tr').first(),'详情').click()
 await ad.locator('dialog .log-detail').waitFor()
 check((await ad.locator('thead th').last().innerText())==='操作'&&!!await ad.locator('dialog .log-detail strong').innerText(),'U08 操作记录详情')

 const image=Buffer.from(await (await imageRequest(product.imageUrl)).arrayBuffer())
 const limit=10*1024*1024
 const padded=Buffer.alloc(limit+1)
 image.copy(padded)
 async function upload(size){
   const formData=new FormData()
   formData.append('file',new Blob([padded.subarray(0,size)],{type:'image/png'}),'size.png')
   return fetch(base+'/api/admin/products/image',{method:'POST',headers:{Authorization:'Bearer '+tokens.get(ad)},body:formData})
 }
 const ok=await upload(limit)
 const imgUrl=(await ok.json()).data.url
 const matches=async()=>Buffer.from(await (await imageRequest(imgUrl)).arrayBuffer()).equals(padded.subarray(0,limit))
 check(ok.ok&&await matches(),'I01 10 MiB 上传并原样读取',ok.status)
 const over=await upload(limit+1)
 check(over.status===413&&(await over.text()).includes('10 MB'),'I02 多一字节拒绝并提示',over.status)
 const profile=await me(p), warehouse=await stock(p)
 await Promise.all(pages.map(page=>page.close()))
 await stop()
 await start()
 const relogin=await call(null,'/auth/login',bad)
 tokens.set(p,relogin.token)
 check(relogin.user.points===profile.points&&relogin.user.address===profile.address&&relogin.user.id===profile.id,
   'D01 重启后账号、资料和积分一致',relogin.user.points)
 check(JSON.stringify(await stock(p))===JSON.stringify(warehouse),'D02 重启后仓库一致',warehouse.length)
 check(await matches(),'D03 重启后图片字节一致')
 for(const [group,count] of Object.entries({R:33,A:7,F:8,C:3,U:8,I:2,D:3})){
   const expected=Array.from({length:count},(_,i)=>group+String(i+1).padStart(2,'0'))
   assert.deepEqual(rows.filter(row=>row.id.startsWith(group)).map(row=>row.id.slice(0,3)),expected)
 }
}

async function run(){
  console.log('Working directory',path.basename(dir))
  const browser = await chromium.launch({executablePath:process.env.QA_CHROME || undefined})
  try {
    console.log('Chromium',browser.version())
    await start()
    const smoke = JSON.parse(execFileSync('pwsh',['-NoProfile','-Command',
      '[Console]::OutputEncoding=[Text.UTF8Encoding]::new($false); & $env:QA_SMOKE -BaseUrl $env:QA_API'],
      {encoding:'utf8',windowsHide:true,env:{...process.env,QA_SMOKE:portal,QA_API:base+'/api'}}))
    assert.ok(smoke.InviteRelation && smoke.SimulatedPayable===1479 && smoke.TransferredInventoryNoticeCount===4)
    fs.writeFileSync(path.join(dir,'smoke.json'),JSON.stringify(smoke,null,2))
    console.log('SMOKE PASS')
    await main(browser)
    console.log('TOTAL',rows.length,'FAILED',fails)
    if(fails)process.exitCode=1
  } finally {await stop(); await browser.close()}
}
run().catch(e=>{console.error(e);process.exitCode=1})
