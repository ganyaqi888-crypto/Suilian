const fs=require('fs'),cp=require('child_process'),path=require('path'),net=require('net'),assert=require('assert')
process.chdir(__dirname)
const exe=path.resolve('../testbin/mihomo-windows-amd64-compatible.exe')
const sleep=ms=>new Promise(r=>setTimeout(r,ms))
async function run(){
 const listener=net.createServer()
 await new Promise(r=>listener.listen(0,'127.0.0.1',r))
 const api=listener.address().port;listener.close()
 const dir=fs.mkdtempSync(path.resolve('verify-'))
 try{
 for(const id of [11,12]){
  let raw=fs.readFileSync('fixture'+id+'.yaml','utf8').replace('external-controller-unix: "./api.sock"','external-controller: 127.0.0.1:'+api).replace('tun:\n  enable: true','tun:\n  enable: false').replace('dns:\n  use-hosts: true\n  enable: true','dns:\n  enable: false').replaceAll('https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/meta/geo/', 'http://127.0.0.1:1/').replaceAll('https://www.gstatic.com/generate_204','http://127.0.0.1:1/test').replaceAll('relay.invalid','127.0.0.1')
  fs.mkdirSync(dir+'/providers',{recursive:true})
  fs.mkdirSync(dir+'/rules',{recursive:true})
  if(process.env.SL_RULES)for(const name of ['geosite','geoip'])fs.copyFileSync(path.resolve(process.env.SL_RULES,name+'.mrs'),dir+'/rules/'+name+'.mrs')
  fs.writeFileSync(dir+'/providers/subfile123.yaml','trojan://sample@relay.invalid:443#Sample')
  fs.writeFileSync(dir+'/config.yaml',raw)
  const child=cp.spawn(exe,['-d',dir],{windowsHide:true})
  let trace='';child.stdout.on('data',d=>trace+=d);child.stderr.on('data',d=>trace+=d)
  try{
   const get=p=>fetch('http://127.0.0.1:'+api+p).then(r=>r.json())
   let auto
   for(let i=0;i<50;i++){await sleep(160);auto=await get('/proxies/Auto').catch(()=>null);if(auto?.now&&auto.now!=='REJECT')break}
   assert.equal(auto?.now,id===11?'Static1':'[1] Sample',trace.slice(-500))
   if(id===11){
    const {rules}=await get('/rules')
    assert.equal(rules.at(-1).proxy,'Auto')
    assert(rules.some(x=>x.payload==='local.invalid'&&x.proxy==='DIRECT'))
    assert(rules.some(x=>x.payload==='always.invalid'&&x.proxy==='Auto'))
    if(process.env.SL_RULES){
     const {providers}=await get('/providers/rules')
     for(const p of ['geositeCN','geoipCN'])assert(providers[p].ruleCount>0)
    }
   }
   console.log('runtime ok',id,auto.now)
  }finally{if(child.exitCode===null)await new Promise(r=>{child.once('exit',r);child.kill()})}
 }
 }finally{if(path.dirname(dir)===__dirname&&path.basename(dir).startsWith('verify-'))fs.rmSync(dir,{recursive:true,force:true})}
}
run().catch(e=>{console.error(e.message);process.exitCode=1})
