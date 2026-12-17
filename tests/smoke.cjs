const fs=require('fs'),cp=require('child_process'),http=require('http'),net=require('net'),path=require('path'),assert=require('assert')
process.chdir(__dirname)
const exe=path.resolve('../testbin/mihomo-windows-amd64-compatible.exe'),servers=[]
const listen=s=>new Promise(r=>{servers.push(s);s.listen(0,'127.0.0.1',()=>r(s.address().port))})
const sleep=ms=>new Promise(r=>setTimeout(r,ms))
let child,down=false,fail=false,trace=''
async function run(){
 let primary=await listen(http.createServer((req,res)=>{if(fail)return req.socket.destroy();res.writeHead(204);res.end()}))
 let third=await listen(http.createServer((req,res)=>{res.writeHead(204);res.end()}))
 let reserve=await listen(http.createServer((req,res)=>{if(down)return req.socket.destroy();res.writeHead(204);res.end()}))
 let slow=await listen(http.createServer((req,res)=>setTimeout(()=>{res.writeHead(204);res.end()},360)))
 for (const [i,server] of servers.entries()) server.on('connect',(req,sock)=>{if((fail&&i===0)||(down&&i===2))return sock.destroy();sock.write("HTTP/1.1 200 Connection established\r\n\r\n");sock.on("error",()=>{});sock.once("data",()=>setTimeout(()=>sock.end("HTTP/1.1 204 No Content\r\nConnection: close\r\n\r\n"),i===3?360:5))})
 let apiServer=net.createServer(),api=await listen(apiServer);apiServer.close()
 let inbound=net.createServer(),port=await listen(inbound);inbound.close()
 const exec=(cmd,args)=>cp.execFileSync(cmd,args,{windowsHide:true,timeout:15000,encoding:'utf8'})
 exec('javac',['-encoding','UTF-8','-d','.','Context.java','JSONObject.java','Fixture.java','../Config.java'])
 exec('java',['app.suilian.mobile.Fixture',''+primary])
 fs.writeFileSync('reserve.yaml','proxies:\n  - {name: Standby, type: http, server: 127.0.0.1, port: '+reserve+'}\n')
 exec(exe,['-d',process.cwd(),'-f',path.resolve('fixture10.yaml'),'-t'])
 console.log('fixed relay syntax passed')
 fs.mkdirSync('providers',{recursive:true})
 fs.writeFileSync('providers/subfile123.yaml','trojan://sample@relay.invalid:443#Sample')
 for(const id of [11,12]){
  const y=fs.readFileSync('fixture'+id+'.yaml','utf8').replaceAll('https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/meta/geo/', 'http://127.0.0.1:1/')
  fs.writeFileSync('smart.yaml',y)
  exec(exe,['-d',process.cwd(),'-f',path.resolve('smart.yaml'),'-t'])
 }
 console.log('smart and local provider syntax passed')
 for(let i=1;i<=9;i++){
 let y=fs.readFileSync('fixture'+i+'.yaml','utf8')
 assert(y.includes('file-descriptor: 3'))
 fs.writeFileSync('raw.yaml',y)
 exec(exe,['-d',process.cwd(),'-f',path.resolve('raw.yaml'),'-t'])
 console.log('syntax passed '+i)
 if(i>=4){assert(y.includes('Route9'));y=y.replace(/(name: Static3[\s\S]*?port: )\d+/,(_,pre)=>pre+third)}
 y=y.replace('external-controller-unix: "./api.sock"','external-controller: 127.0.0.1:'+api).replace('tun:\n  enable: true','tun:\n  enable: false').replace('dns:\n  use-hosts: true\n  enable: true','dns:\n  enable: false').replace(/    type: http\n    url: "https:\/\/example.invalid\/sub"\n    path: .+/g, '    type: file\n    path: ./reserve.yaml').replaceAll('https://www.gstatic.com/generate_204','http://check.invalid/test').replaceAll('interval: 120','interval: 2').replaceAll('interval: 300','interval: 2').replaceAll('interval: 600','interval: 2')
 fs.writeFileSync('test'+i+'.yaml','port: '+port+'\n'+y)
 }
 for(const i of [4,5,6,7,8,9]){
 if(i>=8)fs.writeFileSync('reserve.yaml','proxies:\n'+['Tokyo','HK01','香港 2','US'].map(name=>'  - {name: "'+name+'", type: http, server: 127.0.0.1, port: '+(name==='HK01'?slow:reserve)+'}').join('\n'))
 child=cp.spawn(exe,['-d',process.cwd(),'-f',path.resolve('test'+i+'.yaml')],{windowsHide:true})
 child.stdout.on('data',d=>trace+=d);child.stderr.on('data',d=>trace+=d)
 const check=async expected=>{
 for(let k=0;k<25;k++){
 await sleep(400)
 const probe=http.get({hostname:'127.0.0.1',port,path:'http://check.invalid/test',headers:{Host:'check.invalid'},agent:false},res=>res.resume())
 probe.on('error',()=>{});probe.setTimeout(900,()=>probe.destroy())
 if(child.exitCode!=null)throw Error('core failed')
 let j=await fetch('http://127.0.0.1:'+api+'/proxies/Auto').then(r=>r.json()).catch(()=>null)
 if(k===15)console.log(JSON.stringify(j).slice(0,280));if(j&&j.now===expected){console.log(j.all,j.now);if(i>=8){assert.deepEqual(j.all,['[2] HK01','[2] 香港 2']);return}if(i!==4){assert.deepEqual(j.all,[expected]);return}assert.deepEqual(j.all,['Static1','[2] Standby','Static3','[4] Standby','Static5','Static6','Static7','Static8','Static9']);return}
 }
 throw Error(expected+' not selected')}
 if(i===4){await check('Static1');fail=true;await check('[2] Standby');down=true;await check('Static3');fail=false;await check('Static1')}
 else if(i>=8){down=false;await sleep(1200);await check(i===9?'[2] 香港 2':'[2] HK01')}
 else {fail=true;down=false;await check(i===5?'Static1':i===6?'[2] Standby':'REJECT');if(i===5){await sleep(2700);await check('Static1')}}
 if(i===9){
  const url='http://127.0.0.1:'+api+'/providers/proxies/Route2/'+encodeURIComponent('[2] 香港 2')+'/healthcheck?timeout=5000&url='+encodeURIComponent('http://check.invalid/test')
  const health=await fetch(url).then(r=>r.json())
  assert(health.delay>0,'provider delay failed')
 }
 const stopped=new Promise(r=>child.once('exit',r));child.kill();await stopped;child=null;
 }
}
run().catch(e=>{console.error(e.message,trace.slice(-580));process.exitCode=1}).finally(()=>{child?.kill();servers.forEach(s=>s.close())})
