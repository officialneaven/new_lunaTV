import {createServer} from 'node:http'
import {readFile} from 'node:fs/promises'
import {createHash,randomBytes} from 'node:crypto'
import {networkInterfaces} from 'node:os'
import {execFile} from 'node:child_process'
import {once} from 'node:events'
import assert from 'node:assert/strict'
import QRCode from 'qrcode'

const test = process.argv.includes('--test')
const file = 'Web-Cast-Android.apk'
const dir = new URL('../../../WebCast/',import.meta.url)
const data = await readFile(new URL(file,dir))
const digest = createHash('sha256').update(data).digest('hex').toUpperCase()
assert.ok((await readFile(new URL('SHA256SUMS.txt',dir),'utf8')).includes(digest+'  '+file))
const lan = Object.entries(networkInterfaces()).filter(([name])=>/wi-?fi|wireless/i.test(name)).flatMap(([,n])=>n)
  .find(i=>i.family==='IPv4' && !i.internal && /^(192\.168\.|10\.|172\.(1[6-9]|2\d|3[01])\.)/.test(i.address))
if (!test && !lan) throw Error('Connect to home Wi-Fi first.')
const ip = test?'127.0.0.1':lan.address
const subnet = s => s.split('.').map((part,i)=>Number(part)&Number(lan.netmask.split('.')[i])).join('.')
const path = '/'+randomBytes(24).toString('base64url')+'/'+file
let busy=false, complete=false
const transfer=createServer((req,res)=>{
  if ((!test && subnet(req.socket.remoteAddress)!==subnet(ip)) || req.url!==path ||
     !['GET','HEAD'].includes(req.method) || complete || busy) return res.writeHead(404).end()
  res.writeHead(200,{'Content-Type':'application/vnd.android.package-archive','Content-Disposition':'attachment; filename="'+file+'"',
    'Cache-Control':'no-store','Content-Length':data.length,'Connection':'close'})
  if (req.method==='HEAD') return res.end()
  busy=true
  res.on('close',()=>{busy=false})
  res.on('finish',()=>{complete=true; if(!test){console.log('Transfer finished.');close()}})
  res.end(data)
})
transfer.listen(0,ip)
await once(transfer,'listening')
const url='http://'+ip+':'+transfer.address().port+path
const image = await QRCode.toDataURL(url,{width:420,margin:4,errorCorrectionLevel:'M'})
const page=createServer((req,res)=>{
  if (req.url!=='/' || req.headers.host!=='127.0.0.1:'+page.address().port) return res.writeHead(404).end()
  res.writeHead(200,{'Content-Type':'text/html; charset=utf-8','Cache-Control':'no-store','Content-Security-Policy':"default-src 'none'; img-src data:; style-src 'unsafe-inline'; frame-ancestors 'none'"})
  res.end(`<!doctype html><html lang="vi"><meta charset="UTF-8"><meta name="viewport" content="width=device-width">
  <title>Luna Mobile · Android</title>
  <style>
    *{box-sizing:border-box}body{margin:0;min-height:100dvh;display:grid;place-items:center;color:#f5f4ff;
    background:radial-gradient(ellipse at 76% 16%,#403078,transparent 58%),radial-gradient(ellipse at 0 100%,#233564,transparent 55%),#070812;
    font:16px/1.5 system-ui,sans-serif;text-align:center}main{padding:20px;width:min(100%,590px)}
    h1{font-size:30px;margin:0;letter-spacing:-1px}i{display:inline-block;width:30px;height:30px;box-shadow:-8px 5px #c4b5ff;
    border-radius:50%;transform:rotate(-16deg);margin-right:8px}p{color:#dbd8eb;margin:12px auto}
    img{width:min(44vh,82vw,400px);height:auto;border-radius:20px;box-shadow:0 14px 50px #0005;margin:8px}
    small,details{font-size:14px;color:#bcbad2}details{margin-top:12px}summary{cursor:pointer}code{overflow-wrap:anywhere;color:#e1dcff}
  </style>
  <main><h1><i></i>Luna Mobile</h1><p>Dùng camera điện thoại quét mã khi cùng Wi-Fi với laptop.</p>
  <img alt="Mã tải Luna Mobile cho Android" src="${image}">
  <p><strong>${(data.length / 1048576).toFixed(1)} MiB · Android</strong> &nbsp;·&nbsp; Mã dùng một lần trong 10 phút</p>
  <p>Mở tệp APK và chọn <b>Cập nhật</b> nếu đã cài bản trước.</p>
  <small>Chỉ dùng trên Wi-Fi tin cậy. Tệp được gửi qua HTTP nội bộ.</small>
  <details><summary>Kiểm tra SHA-256</summary><code>${digest}</code></details></main></html>`)
})
page.listen(0,'127.0.0.1')
await once(page,'listening')
const local='http://127.0.0.1:'+page.address().port+'/'
function close(){transfer.close();page.close();transfer.closeIdleConnections();page.closeIdleConnections()}
if(test){
  try {
    assert.ok((await (await fetch(local)).text()).includes('data:image/png;base64,'))
    assert.equal((await fetch(url+'/bad')).status,404)
    assert.equal((await fetch(url,{method:'HEAD'})).status,200)
    assert.equal(createHash('sha256').update(new Uint8Array(await (await fetch(url)).arrayBuffer())).digest('hex').toUpperCase(),digest)
    assert.equal((await fetch(url)).status,404)
    console.log('PASS local QR, APK digest, route restriction, one transfer')
  } finally {close()}
} else {
  console.log('Scan the QR within 10 minutes on trusted Wi-Fi. Close this window to stop.\n'+local)
  execFile('rundll32.exe',['url.dll,FileProtocolHandler',local])
  setTimeout(close,600000).unref()
}
