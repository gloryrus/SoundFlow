const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');let n=0;
function test(origin,sourceGood,cookie,host='soundcloud.com',file='challenge.js'){
 let listener,cookieValue='';const frame={style:{},contentWindow:{},remove(){this.removed=true;}};
 const doc={body:{appendChild(){}},createElement(){return frame;},get cookie(){return cookieValue;},set cookie(s){if(!s.includes('Domain=evil.test'))cookieValue=s.split(';')[0];}};
 const win={addEventListener(k,f){listener=f;},removeEventListener(){}};
 vm.runInNewContext(fs.readFileSync(process.argv[2]+'/'+file,'utf8'),{location:{protocol:'https:',hostname:host},window:win,document:doc,URL});
 if(listener)listener({origin,source:sourceGood?frame.contentWindow:{},data:{cookie}});
 return {r:win.test_check,cookie:cookieValue,frame};
}
let x=test('https://geo.captcha-delivery.com',true,'datadome=SYNTHETIC_CHECK; Path=/; Secure');assert.equal(x.r.passed,true);assert.equal(x.cookie,'datadome=SYNTHETIC_CHECK');assert.equal(x.frame.removed,true);n+=3;
for(const o of ['https://captcha-delivery.com.evil.test','http://geo.captcha-delivery.com','https://evilcaptcha-delivery.com','https://geo.captcha-delivery.com:444']){x=test(o,true,'datadome=BAD');assert.equal(x.r.passed,undefined);assert.equal(x.cookie,'');n+=2;}
x=test('https://geo.captcha-delivery.com',false,'datadome=BAD');assert.equal(x.r.passed,undefined);n++;
for(const cookie of ['oauth_token=BAD','datadome=A\r\nBAD','datadome=A;Domain=evil.test']){x=test('https://geo.captcha-delivery.com',true,cookie);assert.equal(x.r.passed,undefined);n++;}
x=test('https://geo.captcha-delivery.com',true,'datadome=A','evil.test');assert.equal(x.r,undefined);n++;
x=test('https://geo.captcha-delivery.com',true,'datadome=NATIVE_REAL_PROVIDER_FIXTURE','api-v2.soundcloud.com','native-challenge.js');assert.equal(x.r.passed,true);assert.equal(x.cookie,'datadome=NATIVE_REAL_PROVIDER_FIXTURE');n+=2;
for(const host of ['soundcloud.com','api-v2.soundcloud.com.evil.test','evil.test']){x=test('https://geo.captcha-delivery.com',true,'datadome=BAD',host,'native-challenge.js');assert.equal(x.r,undefined);assert.equal(x.cookie,'');n+=2;}
x=test('https://geo.captcha-delivery.com',false,'datadome=BAD','api-v2.soundcloud.com','native-challenge.js');assert.equal(x.r.passed,undefined);assert.equal(x.cookie,'');n+=2;
x=test('https://example.invalid',true,'datadome=BAD','api-v2.soundcloud.com','native-challenge.js');assert.equal(x.r.passed,undefined);assert.equal(x.cookie,'');n+=2;
x=test('https://geo.captcha-delivery.com',true,'oauth_token=BAD','api-v2.soundcloud.com','native-challenge.js');assert.equal(x.r.passed,undefined);assert.equal(x.cookie,'');n+=2;
x=test('https://geo.captcha-delivery.com',true,'datadome=BAD','api-v2.soundcloud.com');assert.equal(x.r,undefined);n++;
for(const loc of [{protocol:'https:',hostname:'api-v2.soundcloud.com'}, {protocol:'http:',hostname:'api-v2.soundcloud.com'}]){
 const w={};const result=vm.runInNewContext(fs.readFileSync(process.argv[2]+'/native-challenge.js','utf8'),{location:loc,window:w,document:{body:null},URL});
 assert.equal(result,false);assert.deepEqual(w,{});n+=2;
}
console.log('Challenge script: '+n+' origin/source/cookie checks passed; synthetic events only');
