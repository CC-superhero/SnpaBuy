// 将每个 HTTP 结果与独立 MySQL 测试库逐笔比对，只读，不查询登录信息。
const fs=require('node:fs')
const path=require('node:path')
const {execFileSync}=require('node:child_process')
const assert=require('node:assert/strict')
const db=process.env.QA_SCHEMA
assert.match(db||'',/^snapbuy_load_\d{8}_\d{6}$/)
const read=name=>JSON.parse(fs.readFileSync(path.join(db,name+'.json'),'utf8'))
const waves=read('summary')
const buyers=read('buyers')
const extended=process.env.QA_EXTENDED==='1'
const sizes=process.env.QA_PEAK_ONLY==='1' && extended ? [5000] : extended ? [100,300,500,1000,3000,5000] : [100,300,500]
const total=sizes.reduce((a,b)=>a+b)
const orders=total+total/10
assert.deepEqual(waves.map(x=>[x.n,x.quantity]),sizes.flatMap(n=>[[n,n],[n,n/10]]))
function query(sql){
  const res=execFileSync('mysql',['--no-defaults','--host=127.0.0.1','--port=3306',
    '--user='+process.env.DB_USER,'--batch','--skip-column-names','--raw','--default-character-set=utf8mb4',db],
    {input:sql,encoding:'utf8',maxBuffer:10*1024*1024,windowsHide:true})
  return res.trim().split(/\r?\n/).filter(Boolean).map(line=>JSON.parse(line))
}
const receipts=query("select json_array(request_id,buyer_id,product_id,inventory_id,coupon_id,paid_amount,points_to_use) from purchase_receipts")
const stock=new Map(query("select json_array(id,json_array(product_id,owner_id,quantity,status,purchase_price)) from inventory_items"))
const products=new Map(query("select json_array(id,json_array(total_quantity,remaining_quantity)) from products"))
const coupons=new Map(query("select json_array(id,json_array(owner_id,amount,used+0)) from coupons"))
const accounts=new Map(query("select json_array(id,json_array(inviter_id,points)) from user_accounts"))
const ledger=query("select json_array(owner_id,change_type,change_amount) from points_ledger")
const issues=[]
function inspect(ok,what,id){
  if(!ok)issues.push([what,id])
}
const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b)
const accountMap=new Map(buyers.map(b=>[b.buyerId,b]))
const idx=new Map(receipts.map(row=>[row[0],row]))
const redeemed=new Set(),items=new Set(),purchased=new Map(),invites=new Map()
const add=(m,k,n=1)=>m.set(k,(m.get(k)||0)+n)
const result=[]
const countByCategory=new Map()
for(const [owner,type,amount] of ledger){
  const value={ADMIN_GRANT:200,PURCHASE_SPEND:-100,PURCHASE_REWARD:11400,INVITE_REWARD:11.4}[type]
  inspect(amount===value,'流水金额',owner)
  add(countByCategory,owner+':'+type)
}
for(const wave of waves){
  const {n,quantity,productId}=wave
  const rows=read('wave-'+productId)
  const found=receipts.filter(row=>row[2]===productId)
  inspect(rows.length===n&&new Set(rows.map(r=>r.buyerId)).size===n,'请求人数',productId)
  inspect(same(products.get(productId),[quantity,quantity-found.length])&&found.length===quantity,'库存或订单数',productId)
  inspect(wave.errors===0&&wave.paid===quantity&&wave.soldOut===n-quantity,'响应分布',productId)
  for(const row of rows){
    const {buyerId,couponId,outcome}=row
    const b=accountMap.get(buyerId)
    const req='qa-'+productId+'-'+buyerId
    const rec=idx.get(req)
    inspect(b?.group===n&&row.productId===productId&&couponId===b.coupons[n===quantity?0:1],'请求分组',req)
    inspect(same(coupons.get(couponId),[buyerId,50,outcome==='paid'?1:0]),'券归属或核销',req)
    if(outcome!=='paid'){
      inspect(!rec,'未成交却有订单',req)
      continue
    }
    inspect(same(rec,[req,buyerId,productId,row.inventoryId,couponId,1140,100]),'回执与订单不符',req)
    inspect(same(stock.get(row.inventoryId),[productId,buyerId,1,'OWNED',1200]),'仓库信息',req)
    items.add(row.inventoryId)
    redeemed.add(couponId)
    add(purchased,buyerId)
    add(invites,b.inviterId)
  }
  result.push({productId,n,quantity,orders:found.length,remaining:products.get(productId)[1],
    inventory:[...stock.values()].filter(v=>v[0]===productId).length,paidAmount:found.reduce((a,v)=>a+v[5],0)})
}
for(const b of buyers){
  const id=b.buyerId
  const count=purchased.get(id)||0
  inspect(same(accounts.get(id),[b.inviterId,200+11300*count]),'买家余额或邀请关系',id)
  inspect(countByCategory.get(id+':ADMIN_GRANT')===1&&countByCategory.get(id+':PURCHASE_REWARD')===count&&
    countByCategory.get(id+':PURCHASE_SPEND')===count,'买家流水条数',id)
}
for(const [id,n] of invites){
  inspect(accounts.get(id)?.[1]===n*1140/100&&countByCategory.get(id+':INVITE_REWARD')===n,'邀请奖励或流水',id)
}
inspect(accounts.size===total+total/100+1&&accountMap.size===total&&invites.size===total/100,'账号总数')
inspect(receipts.length===orders&&stock.size===orders&&items.size===orders&&idx.size===orders,'订单与库存唯一性')
inspect(coupons.size===total*2&&redeemed.size===orders&&[...coupons.values()].filter(c=>c[2]).length===orders,'优惠券数量')
inspect(ledger.length===total+3*orders,'流水总数')
const audit={db,accounts:accounts.size,buyers:accountMap.size,hosts:invites.size,orders:receipts.length,
  paidAmount:receipts.reduce((a,x)=>a+x[5],0),inventory:stock.size,used:redeemed.size,coupons:coupons.size,
  ledger:ledger.length,result,issues}
fs.writeFileSync(path.join(db,'audit.json'),JSON.stringify(audit,null,2))
console.log(JSON.stringify({...audit,issues:issues.slice(0,8),issueCount:issues.length}))
if(issues.length)process.exitCode=1
