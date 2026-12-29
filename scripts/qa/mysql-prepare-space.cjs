// 仅用于新建且还没有抢购记录的本机 MySQL 8 压测库。先启动一次应用建表，再停服务执行。
const {execFileSync}=require('node:child_process')
const assert=require('node:assert/strict')
const db=process.env.QA_SCHEMA
assert.match(db||'',/^snapbuy_load_\d{8}_\d{6}$/)
function sql(input) {
  return execFileSync('mysql',['--no-defaults','--protocol=TCP','--host=127.0.0.1','--port=3306',
    '--user='+process.env.DB_USER,'--batch','--skip-column-names',db],{input,encoding:'utf8',windowsHide:true}).trim()
}
assert.equal(sql("SELECT (SELECT COUNT(*) FROM trade_details)+(SELECT COUNT(*) FROM inventory_items)"),'0')
for(const table of ['inventory_items','trade_details','inventory_orders','inventory_batches','points_ledger']){
  const size=table==='points_ledger'?'16M':'8M'
  sql('ALTER TABLE '+table+' FORCE, AUTOEXTEND_SIZE='+size)
}
console.log(sql("SELECT name,file_size,autoextend_size FROM information_schema.innodb_tablespaces WHERE substring_index(name,'/',1)=database() AND autoextend_size>0"))
