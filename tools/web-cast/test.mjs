import { chromium } from 'playwright-core'
import { gunzipSync } from 'node:zlib'
import { spawn } from 'node:child_process'
import { once } from 'node:events'
import assert from 'node:assert/strict'

const server = spawn(process.execPath,['local.mjs'])
await once(server.stdout,'data')
const base = 'http://127.0.0.1:18765/'
let browser
try {
  browser = await chromium.launch(process.env.CHROME_PATH ? {executablePath:process.env.CHROME_PATH} : {channel:'msedge'})
  const ui = await browser.newPage({viewport:{width:1060,height:975}})
  const tv = await browser.newPage()
  await tv.goto(base)
  const calls = []
  ui.on('pageerror',e => console.error(e.message))
  await ui.route('**/api/*',async route => {
    const data = new URLSearchParams(route.request().postData())
    assert.equal(data.get('pin'),'123456')
    const act = data.get('act')
    calls.push(act)
    if (act === 'split') assert.equal(data.get('text'),'https://example.org/\nhttps://example.net/')
    if (act !== 'cast') return route.fulfill({json:{ok:true}})
    const offer = gunzipSync(Buffer.from(data.get('text'),'base64url')).toString()
    assert.ok(offer.includes('m=video') && !offer.includes('m=audio') && offer.length < 32768)
    const answer = await tv.evaluate(async sdp => {
      const receiver = window.receiver = new RTCPeerConnection({iceServers:[]})
      const video = document.createElement('video')
      document.body.replaceChildren(video)
      video.muted = true
      receiver.ontrack = ({streams}) => { video.srcObject = streams[0]; video.play() }
      await receiver.setRemoteDescription({type:'offer',sdp:sdp.split('\r\n').filter(x=>!x.startsWith('a=candidate:')).join('\r\n')})
      await receiver.setLocalDescription(await receiver.createAnswer())
      if (receiver.iceGatheringState !== 'complete') await new Promise(resolve => {
        receiver.onicegatheringstatechange = () => {if(receiver.iceGatheringState==='complete')resolve()}
      })
      return receiver.localDescription.sdp
    },offer)
    return route.fulfill({json:{ok:true,answer}})
  })
  await ui.goto(base)
  if(process.env.WEBCAST_PREVIEW) await ui.screenshot({path:process.env.WEBCAST_PREVIEW})
  await ui.fill('#host','192.168.50.25:8765')
  await ui.fill('#pin','123456')
  await ui.click('#pair')
  await ui.fill('#urls','https://example.org\nhttps://example.net')
  await ui.click('#split')
  await ui.waitForFunction(() => document.querySelector('#message').textContent.includes('Đã gửi'))
  await ui.click('#send')
  await ui.fill('#urls','file:///bad')
  await ui.click('#send')
  await ui.waitForFunction(() => document.querySelector('#message').classList.contains('error'))
  assert.deepEqual(calls,['ping','split','tabs'])
  // Synthetic tab frames only. No real screen or user content is captured.
  await ui.evaluate(() => {
    navigator.mediaDevices.getDisplayMedia = async () => {
      const canvas = document.createElement('canvas')
      canvas.width=320;canvas.height=180
      const ctx=canvas.getContext('2d')
      setInterval(() => {ctx.fillStyle='teal';ctx.fillRect(0,0,320,180);ctx.fillStyle='white';ctx.fillText(String(Date.now()),10,50)},65)
      const stream=canvas.captureStream(15)
      stream.getVideoTracks()[0].getSettings=()=>({displaySurface:'browser'})
      return stream
    }
  })
  await ui.click('#share')
  await tv.waitForFunction(()=>document.querySelector('video')?.currentTime > 0.2,null,{timeout:15000})
  await ui.click('#stop')
  assert.ok(await ui.isVisible('#share'))
  assert.deepEqual(calls,['ping','split','tabs','cast'])
  assert.equal((await fetch(base+'api/127.0.0.1:8765',{method:'POST',headers:{origin:base.slice(0,-1)}})).status,403)
  console.log('PASS pairing, tab group, split, URL validation, WebRTC video frames, stop, local-only proxy')
} finally {
  await browser?.close()
  server.kill()
}
