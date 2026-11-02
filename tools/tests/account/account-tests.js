const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');let checks=0;
async function run(op,options={}){let calls=[];let responses=options.responses||[];let context={location:{protocol:'https:',hostname:options.host||'soundcloud.com',port:''},window:{},fetch:async(url,opt)=>{calls.push({url,opt});let r=responses.shift()||{status:200,body:{id:123}};if(r.error)throw new Error('network');return{status:r.status,ok:r.status>=200&&r.status<300,text:async()=>r.bad?'bad':JSON.stringify(r.body||{})};}};vm.runInNewContext(fs.readFileSync((process.argv[2]||'.')+'/'+op+'.js','utf8'),context);for(let i=0;i<25;i++)await new Promise(r=>setImmediate(r));return {r:context.window.test_key,calls};}
(async()=>{for(const op of ['LIKE','UNLIKE','CREATE']){const x=await run(op,{responses:[{status:200,body:{id:123}},{status:op==='CREATE'?201:204,body:{id:900}}]});assert.equal(x.r.ok,true);assert.equal(x.calls.length,2);assert.equal(x.calls[1].opt.credentials,'include');assert.equal(x.calls[1].opt.redirect,'error');checks+=4;}
let x=await run('LIKE',{host:'evil.test'});assert.equal(x.calls.length,0);checks++;
x=await run('LIKE',{responses:[{status:200,body:{id:999}}]});assert.equal(x.r.reason,'ACCOUNT_MISMATCH');assert.equal(x.calls.length,1);checks+=2;
for(const status of [401,403,429,500]){x=await run('LIKE',{responses:[{status:200,body:{id:123}},{status}]});assert.equal(x.r.ok,false);assert.equal(x.r.status,status);assert.equal(x.calls.length,2);checks+=3;}
x=await run('ADD',{responses:[{status:200,body:{id:123}},{status:200,body:{user_id:123,track_count:1,tracks:[{id:456}]}}]});assert.equal(x.r.ok,true);assert.equal(x.calls.length,2);checks+=2;
x=await run('ADD',{responses:[{status:200,body:{id:123}},{status:200,body:{user_id:999,track_count:0,tracks:[]}}]});assert.equal(x.r.reason,'NOT_OWNER');assert.equal(x.calls.length,2);checks+=2;
x=await run('ADD',{responses:[{status:200,body:{id:123}},{status:200,body:{user_id:123,track_count:10,tracks:[{id:111}]}}]});assert.equal(x.r.reason,'INCOMPLETE_PLAYLIST');assert.equal(x.calls.length,2);checks+=2;
x=await run('ADD',{responses:[{status:200,body:{id:123}},{status:200,body:{user_id:123,track_count:2,tracks:[{id:111},{id:222}]}},{status:200}]});assert.equal(x.r.ok,true);assert.deepEqual(JSON.parse(x.calls[2].opt.body).playlist.tracks,[111,222,456]);checks+=2;
x=await run('CREATE',{responses:[{status:200,body:{id:123}},{error:true}]});assert.equal(x.r.ok,false);assert.equal(x.r.reason,'UNKNOWN_OUTCOME');assert.equal(x.calls.length,2);checks+=3;
x=await run('CREATE',{responses:[{status:200,body:{id:123}},{status:201,bad:true}]});assert.equal(x.r.ok,false);assert.equal(x.r.reason,'UNKNOWN_OUTCOME');checks+=2;
for(const id of [undefined,'not-an-id']){x=await run('CREATE',{responses:[{status:200,body:{id:123}},{status:201,body:id===undefined?{}:{id}}]});assert.equal(x.r.ok,false);assert.equal(x.r.reason,'UNKNOWN_OUTCOME');checks+=2;}
// Shared first-party page: verify identity once per short burst, never across an expired/changed identity.
let count=0, me=123;const page={location:{protocol:'https:',hostname:'soundcloud.com',port:''},window:{},fetch:async(url,opt)=>{count++;const isMe=url.includes('/me?');return {status:isMe?200:204,ok:true,text:async()=>JSON.stringify(isMe?{id:me}:{})};}};
const code=fs.readFileSync((process.argv[2]||'.')+'/LIKE.js','utf8');async function execute(){delete page.window.test_key;vm.runInNewContext(code,page);for(let i=0;i<25;i++)await new Promise(r=>setImmediate(r));return page.window.test_key;}
assert.equal((await execute()).ok,true);assert.equal(count,2);assert.equal((await execute()).ok,true);assert.equal(count,3);checks+=4;
page.window.__volnaVerifiedIdentity.at-=31000;assert.equal((await execute()).ok,true);assert.equal(count,5);checks+=2;
page.window.__volnaVerifiedIdentity.c='DIFFERENT_SYNTHETIC_CLIENT';me=999;assert.equal((await execute()).reason,'ACCOUNT_MISMATCH');assert.equal(count,6);checks+=2;

// Exact user sequence: confirmed LIKE then immediate UNLIKE. Synthetic server responses only.
for(const failedUnlike of [false,true]){
 let calls=[], unlike=false;const ctx={location:{protocol:'https:',hostname:'soundcloud.com',port:''},window:{},fetch:async(url,opt)=>{calls.push({url,method:opt.method});const isMe=url.includes('/me?');const status=isMe?200:unlike&&failedUnlike?403:204;return {status,ok:status>=200&&status<300,headers:{get:()=> 'application/json'},text:async()=>JSON.stringify(isMe?{id:123}:status===403?{url:'https://geo.captcha-delivery.com/captcha/?SYNTHETIC_SECRET'}:{})};}};
 const codeFor=op=>fs.readFileSync((process.argv[2]||'.')+'/'+op+'.js','utf8');
 vm.runInNewContext(codeFor('LIKE'),ctx);for(let i=0;i<25;i++)await new Promise(r=>setImmediate(r));
 assert.equal(ctx.window.test_key.ok,true);assert.equal(ctx.window.test_key.diag.stage,'WRITE_LIKE');assert.equal(ctx.window.test_key.diag.writeCalls,1);assert.equal(calls.length,2);checks+=4;
 delete ctx.window.test_key;unlike=true;vm.runInNewContext(codeFor('UNLIKE'),ctx);vm.runInNewContext(codeFor('UNLIKE'),ctx);for(let i=0;i<25;i++)await new Promise(r=>setImmediate(r));
 const r=ctx.window.test_key;assert.equal(r.ok,!failedUnlike);assert.equal(r.diag.stage,'WRITE_UNLIKE');assert.equal(r.diag.method,'DELETE');assert.equal(r.diag.http,failedUnlike?403:204);assert.equal(r.diag.identityCache,true);assert.equal(r.diag.readCalls,0);assert.equal(r.diag.writeCalls,1);assert.equal(r.diag.apiCalls,1);assert.equal(r.diag.responses,1);assert.equal(calls.length,3);assert.equal(r.diag.events.length,1);assert.ok(r.diag.events[0].ms>=0);assert.ok(r.diag.totalMs>=0);checks+=13;
 vm.runInNewContext(codeFor('UNLIKE'),ctx);for(let i=0;i<25;i++)await new Promise(r=>setImmediate(r));assert.equal(calls.length,3);checks++;
 const safe=JSON.stringify(r.diag);assert.ok(!safe.includes('test_only_not_real'));assert.ok(!safe.includes('captcha-delivery'));assert.ok(!safe.includes('SYNTHETIC_SECRET'));checks+=3;
}
x=await run('UNLIKE',{responses:[{status:403,body:{url:'https://geo.captcha-delivery.com/captcha/?fixture'}}]});assert.equal(x.r.diag.stage,'READ_ACCOUNT');assert.equal(x.r.diag.method,'GET');assert.equal(x.r.diag.writeCalls,0);assert.equal(x.r.sent,false);assert.equal(x.calls.length,1);checks+=5;
x=await run('UNLIKE',{responses:[{status:200,body:{id:123}},{error:true}]});assert.equal(x.r.diag.stage,'WRITE_UNLIKE');assert.equal(x.r.diag.http,0);assert.equal(x.r.diag.writeCalls,1);assert.equal(x.r.diag.responses,1);assert.equal(x.r.reason,'UNKNOWN_OUTCOME');assert.equal(x.calls.length,2);checks+=6;
x=await run('ADD',{responses:[{status:200,body:{id:123}},{status:403}]});assert.equal(x.r.diag.stage,'READ_PLAYLIST');assert.equal(x.r.diag.writeCalls,0);checks+=2;
x=await run('ADD',{responses:[{status:200,body:{id:123}},{status:200,body:{user_id:123,track_count:0,tracks:[]}},{status:403}]});assert.equal(x.r.diag.stage,'WRITE_ADD');assert.equal(x.r.diag.writeCalls,1);checks+=2;
x=await run('CREATE',{responses:[{status:200,body:{id:123}},{status:403}]});assert.equal(x.r.diag.stage,'WRITE_CREATE');assert.equal(x.r.diag.method,'POST');assert.equal(x.r.diag.writeCalls,1);checks+=3;

// PREPARE is read-only, then a real tap reuses identity without another GET.
x=await run('PREPARE',{responses:[{status:200,body:{id:123}}]});assert.equal(x.r.prepared,true);assert.equal(x.calls.length,1);assert.equal(x.calls[0].opt.method,'GET');assert.equal(x.r.diag.writeCalls,0);checks+=4;
for(const denyWarm of [false,true]){
 let release;const wait=new Promise(r=>release=r);let calls=[];
 const ctx={location:{protocol:'https:',hostname:'soundcloud.com',port:''},window:{},fetch:async(url,opt)=>{calls.push({url,method:opt.method});if(url.includes('/me?')){await wait;return {status:denyWarm?403:200,ok:!denyWarm,text:async()=>JSON.stringify(denyWarm?{}:{id:123})};}return {status:204,ok:true,text:async()=>''};}};
 const prep=fs.readFileSync((process.argv[2]||'.')+'/PREPARE.js','utf8').replace('K="test_key"','K="warm_key"');const like=fs.readFileSync((process.argv[2]||'.')+'/LIKE.js','utf8');
 vm.runInNewContext(prep,ctx);vm.runInNewContext(like,ctx);assert.equal(calls.length,1);assert.equal(ctx.window.test_key.pending,true);checks+=2;
 release();for(let i=0;i<35;i++)await new Promise(r=>setImmediate(r));
 assert.equal(ctx.window.warm_key.ok,!denyWarm);assert.equal(ctx.window.warm_key.diag.writeCalls,0);assert.equal(ctx.window.test_key.ok,!denyWarm);assert.equal(ctx.window.test_key.diag.identityShared,true);assert.equal(ctx.window.test_key.diag.readCalls,0);assert.equal(ctx.window.test_key.diag.writeCalls,denyWarm?0:1);assert.equal(calls.length,denyWarm?1:2);checks+=7;
 if(denyWarm){assert.equal(ctx.window.test_key.diag.stage,'READ_ACCOUNT');assert.equal(ctx.window.test_key.status,403);checks+=2;}
 else{delete ctx.window.test_key;vm.runInNewContext(like,ctx);for(let i=0;i<25;i++)await new Promise(r=>setImmediate(r));assert.equal(ctx.window.test_key.diag.identityCache,true);assert.equal(calls.length,3);assert.equal(calls.filter(c=>c.method==='GET').length,1);checks+=3;}
}
x=await run('PREPARE',{responses:[{status:200,body:{id:999}}]});assert.equal(x.r.reason,'ACCOUNT_MISMATCH');assert.equal(x.calls.length,1);assert.equal(x.r.diag.writeCalls,0);checks+=3;
// REMOVE preserves order and every other track; no mutation on incomplete/foreign snapshots.
for(const tracks of [[{id:111},{id:456},{id:222}],[{id:456}],[]]){
 const x=await run('REMOVE',{responses:[{status:200,body:{id:123}},{status:200,body:{user_id:123,track_count:tracks.length,tracks}},{status:200}]});
 assert.equal(x.r.ok,true);assert.equal(x.calls.length,tracks.length?3:2);checks+=2;
 if(tracks.length){assert.equal(x.calls[2].opt.method,'PUT');assert.deepEqual(JSON.parse(x.calls[2].opt.body).playlist.tracks,tracks.filter(t=>t.id!==456).map(t=>t.id));assert.equal(x.r.diag.stage,'WRITE_REMOVE');checks+=3;}
}
for(const [owner,count,tracks,reason] of [[999,1,[{id:456}],'NOT_OWNER'],[123,4,[{id:456}],'INCOMPLETE_PLAYLIST']]){
 const x=await run('REMOVE',{responses:[{status:200,body:{id:123}},{status:200,body:{user_id:owner,track_count:count,tracks}}]});assert.equal(x.r.ok,false);assert.equal(x.r.reason,reason);assert.equal(x.calls.length,2);assert.equal(x.r.diag.writeCalls,0);checks+=4;
}
const deniedRemoval=await run('REMOVE',{responses:[{status:200,body:{id:123}},{status:200,body:{user_id:123,track_count:1,tracks:[{id:456}]}},{status:403}]});assert.equal(deniedRemoval.r.ok,false);assert.equal(deniedRemoval.calls.length,3);checks+=2;
console.log('Account browser script: '+checks+' checks passed (stub fetch only, no real account)');})().catch(e=>{console.error(e);process.exit(1)});
