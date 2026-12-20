import {createServer} from 'node:http'
import {readFile} from 'node:fs/promises'
import {isIPv4} from 'node:net'
import {execFile} from 'node:child_process'
const host = '127.0.0.1:18765'
const types = new Map([['/','text/html'],['/cast.js','text/javascript'],['/style.css','text/css']])
const server = createServer(async (req,res) => {
  const error = code => res.writeHead(code).end()
  if (req.headers.host !== host) return error(403)
  res.setHeader('Cache-Control','no-store')
  res.setHeader('Content-Security-Policy',"default-src 'self'; frame-ancestors 'none'; base-uri 'none'")
  try {
    if (req.method === 'GET' && types.has(req.url)) {
      const data = await readFile(new URL('extension'+(req.url==='/'?'/index.html':req.url),import.meta.url))
      return res.writeHead(200,{'Content-Type':types.get(req.url)+'; charset=utf-8'}).end(data)
    }
    const match = req.url.match(/^\/api\/([\d.]+):(876[5-9]|877[0-5])$/)
    if (!match || req.method !== 'POST' || req.headers.origin !== 'http://'+host ||
        !isIPv4(match[1]) || !/^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(match[1])) return error(403)
    let body = ''
    for await (const part of req) {body += part; if(body.length > 8192) return error(413)}
    if (!['ping','tabs','split','cast'].includes(new URLSearchParams(body).get('act'))) return error(400)
    const result = await fetch('http://'+match[1]+':'+match[2]+'/api',{
      method:'POST',redirect:'error',body:new URLSearchParams(body),signal:AbortSignal.timeout(7500)
    })
    const data = await result.json()
    res.writeHead(result.status,{'Content-Type':'application/json'}).end(JSON.stringify(data))
  } catch { error(502) }
})
function launch() {
  console.log('Web Cast · http://'+host)
  if(process.argv.includes('--open')) execFile('rundll32.exe',['url.dll,FileProtocolHandler','http://'+host])
}
server.on('error', e => {if(e.code==='EADDRINUSE') launch(); else throw e})
server.listen(18765,'127.0.0.1',launch)
