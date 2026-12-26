// 仅用于本地、全新、独立的 SnapBuy 压测实例。严禁指向预览或业务库。
const http = require('node:http')
const fs = require('node:fs')
const path = require('node:path')
const assert = require('node:assert/strict')
const { performance } = require('node:perf_hooks')
const { randomBytes } = require('node:crypto')
const { setTimeout: delay } = require('node:timers/promises')
const db = process.env.QA_SCHEMA
assert.match(db || '',/^snapbuy_load_\d{8}_\d{6}$/)
let out = path.resolve(db)
const extended = process.env.QA_EXTENDED === '1'
const sizes = process.env.QA_PEAK_ONLY==='1' && extended ? [5000] : extended ? [100,300,500,1000,3000,5000] : [100,300,500]
const total = sizes.reduce((a,b)=>a+b)
let origin = extended ? 'http://127.0.0.1:18083/api' : 'http://127.0.0.1:18082/api'
const separateSetup = extended && process.env.QA_PREPARE === '1'
if(separateSetup) origin = 'http://127.0.0.1:18084/api'
const adminCreds = {phone:'13800000000', password:'SnapBuy@123'}
const trialPassword = randomBytes(18).toString('hex')
const log = (...args) => console.log(new Date().toISOString(), ...args)
async function api(route,token,body) {
  const resp=await fetch(origin+route,{
    method:'POST', headers:{'Content-Type':'application/json',...(token?{Authorization:'Bearer '+token}:{})},
    body:JSON.stringify(body ?? {}),signal:AbortSignal.timeout(30000)
  })
  const result=await resp.json()
  if (!resp.ok || result.code!==0) throw Error(route+' HTTP '+resp.status+' '+result.message)
  return result.data
}
async function batch(n,parallel,fn) {
  let index=0
  const result=[]
  await Promise.all(Array.from({length:parallel},async()=>{
    while(index<n){
      const i=index++
      result[i]=await fn(i)
    }
  }))
  return result
}
const letters='零一二三四五六七八九'
const label=n=>String(n).padStart(extended?5:3,'0').split('').map(d=>letters[d]).join('')
async function register(i,code,isInviter=false){
  const phone='19988'+String(i).padStart(6,'0')
  const nickname=(isInviter?'邀请人':'买家')+label(i)
  const res=await api('/auth/register',null,{nickname,phone,password:trialPassword,inviteCode:code,verificationCode:'123456'})
  const login=await api('/auth/login',null,{phone,password:trialPassword})
  assert.equal(login.user.id,res.user.id)
  return login
}
async function main(){
  const admin=await api('/auth/login',null,adminCreds)
  const ops=(route,body)=>api('/admin'+route,admin.token,body)
  const stats=await ops('/dashboard')
  assert.ok(stats.users===1&&stats.products===3&&stats.inventoryItems===0&&stats.pointsIssued===0,'需要全新独立库')
  assert.deepEqual(await ops('/settings'),{purchasePointsPerYuan:10,invitePointsPerYuan:0.01,couponAmount:50})
  fs.mkdirSync(out)
  log('fresh instance',db)
  const hosts=await batch(total/100,3,i=>register(i+1,admin.user.inviteCode,true))
  const groups=[]
  let offset=0
  for(const n of sizes){
    let ready=0
    const people=await batch(n,extended?20:6,async i=>{
      const host=hosts[Math.floor((offset+i)/100)].user
      const {user,token}=await register(offset+i+101,host.inviteCode)
      assert.equal(user.inviterId,host.id)
      const balance=await ops('/users/points',{id:user.id,data:{amount:200,memo:'压测初始积分'}})
      assert.equal(balance.points,200)
      const c1=await ops('/users/coupons',{id:user.id,data:{amount:50}})
      const c2=await ops('/users/coupons',{id:user.id,data:{amount:50}})
      if (++ready%100===0) log('ready',offset+ready)
      return {buyerId:user.id,inviterId:host.id,token,coupons:[c1.id,c2.id]}
    })
    offset+=n
    groups.push({n,people})
    fs.writeFileSync(path.join(out,'buyers.json'),JSON.stringify(groups.flatMap(g=>g.people.map(({token,...person})=>({group:g.n,...person}))),null,2))
  }
  const expected=total+hosts.length+1
  assert.equal((await ops('/dashboard')).users,expected)
  if(!separateSetup) return benchmark(groups,ops)
  origin='http://127.0.0.1:18083/api'
  // 可对仅含同一批准备数据的独立副本复测。令牌只驻留在当前进程内。
  for(let i=1;i<=4;i++){
    const gate=path.resolve(db,'start-'+i)
    log('prepared; waiting for',gate)
    while(!fs.existsSync(gate)) await delay(1000)
    const target=fs.readFileSync(gate,'utf8').trim()
    if(target==='stop') return
    assert.match(target,/^snapbuy_load_\d{8}_\d{6}$/)
    out=path.resolve(target)
    if(target!==db){
      fs.mkdirSync(out)
      fs.copyFileSync(path.resolve(db,'buyers.json'),path.join(out,'buyers.json'))
    }
    const stats=await ops('/dashboard')
    assert.ok(stats.users===expected && stats.inventoryItems===0 && stats.products===3 && stats.pointsIssued===total*200)
    summary.length=0
    await benchmark(groups,ops)
    if(target===db) return
  }
}
async function benchmark(groups,ops){
  const agents=Array.from({length:Math.max(...sizes)},()=>new http.Agent({keepAlive:true,maxSockets:1}))
  try {
    for(const {n,people} of groups){
      for(const mode of [0,1]){
        const quantity=mode?n/10:n
        const name='实测'+n+'人·'+(mode?'限量':'足量')
        const product=await ops('/products/create',{name,quantity,price:1200,imageUrl:'/images/earbuds.svg',
          description:'并发验收，限每个测试账号本轮确认一次',saleStartAt:'2025-01-01T00:00:00',online:true})
        assert.equal(product.saleStatus,'ON_SALE')
        await runWave(people,mode,quantity,product,agents.slice(0,n))
        await delay(1500)
      }
    }
    log('completed',await ops('/dashboard'))
  } finally {agents.forEach(a=>a.destroy())}
}

function send(agent,route,token,body) {
  return new Promise(resolve=>{
    const start=performance.now()
    let sent,done=false
    const finish=(status,message,data)=>{
      if(done)return
      done=true
      clearTimeout(timer)
      resolve({status,message,data,start,sent,elapsed:performance.now()-start,reused:req.reusedSocket})
    }
    const req=http.request(origin+route,{agent,method:'POST',
      headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'}},res=>{
      let str=''
      res.setEncoding('utf8')
      res.on('data',s=>str+=s)
      res.on('error',e=>finish(0,e.code))
      res.on('end',()=>{
        try{
          const r=JSON.parse(str)
          finish(res.statusCode,r.message,r.code===0?r.data:null)
        }catch{finish(res.statusCode,'invalid JSON')}
      })
    })
    const timer=setTimeout(()=>{finish(0,'timeout');req.destroy()},60000)
    req.on('error',e=>finish(0,e.code))
    req.on('finish',()=>{sent=performance.now()})
    req.end(body)
  })
}
const ms=n=>Math.round(n*100)/100
function metrics(times){
  times.sort((a,b)=>a-b)
  const pct=q=>ms(times[Math.ceil(times.length*q)-1])
  return {count:times.length,p50:pct(.5),p95:pct(.95),p99:pct(.99),max:pct(1)}
}
const summary=[]
async function runWave(people,mode,quantity,product,agents) {
  const n=people.length
  const orders=people.map(p=>JSON.stringify({id:product.id,data:{requestId:'qa-'+product.id+'-'+p.buyerId,
    expectedPrice:1200,pointsToUse:100,couponId:p.coupons[mode]}}))
  await batch(n,n>500?75:25,async i=>{
    const res=await send(agents[i],'/products/detail',people[i].token,JSON.stringify({id:product.id}))
    assert.equal(res.data?.remainingQuantity,quantity,'预热失败 '+res.status+' '+res.message)
  })
  const route='/user/products/purchase'
  const time=new Date().toISOString()
  const t0=performance.now()
  const result=await Promise.all(people.map((p,i)=>send(agents[i],route,p.token,orders[i])))
  const duration=performance.now()-t0
  const rows=result.map((r,i)=>({
    buyerId:people[i].buyerId,productId:product.id,couponId:people[i].coupons[mode],
    status:r.status,outcome:r.status===200&&r.data?.simulatedPayable===1140?'paid':
      r.status===400&&r.message==='商品已售罄'?'soldOut':'error',
    inventoryId:r.data?.inventoryId||null,payable:r.data?.simulatedPayable??null,
    ms:ms(r.elapsed),startMs:ms(r.start-t0),sentMs:r.sent?ms(r.sent-t0):null,
    message:r.message
  }))
  const paid=rows.filter(r=>r.outcome==='paid')
  const sold=rows.filter(r=>r.outcome==='soldOut')
  const record={time,n,quantity,productId:product.id,reused:result.filter(r=>r.reused).length,
    startSpreadMs:Math.max(...rows.map(r=>r.startMs)),lastSendMs:Math.max(...rows.map(r=>r.sentMs)),
    durationMs:ms(duration),rps:ms(n*1000/duration),paid:paid.length,soldOut:sold.length,
    errors:n-paid.length-sold.length,all:metrics(rows.map(r=>r.ms)),success:metrics(paid.map(r=>r.ms))}
  summary.push(record)
  fs.writeFileSync(path.join(out,'wave-'+product.id+'.json'),JSON.stringify(rows,null,2))
  fs.writeFileSync(path.join(out,'summary.json'),JSON.stringify(summary,null,2))
  log(record)
  if (record.errors||paid.length!==quantity) process.exitCode=1
}
main().catch(err=>{console.error(err.message);process.exitCode=1})
