'use strict'
const el = id => document.getElementById(id)
const extension = location.protocol === 'chrome-extension:'
let current, endpoint, pin, timeout
function statusText(text, error = false) {
  el('message').textContent = text
  el('message').className = error ? 'error' : ''
}
function paired(on) {
  el('split').disabled = el('send').disabled = el('share').disabled = !on
  if (!on) endpoint = pin = null
}
async function request(act, text = '') {
  const body = new URLSearchParams({pin, act, text})
  if (body.toString().length > 8192) throw Error('Dữ liệu quá dài. Hãy gửi ít trang hơn.')
  const result = await fetch(extension ? 'http://' + endpoint + '/api' : '/api/' + endpoint, {
    method:'POST', body, credentials:'omit', redirect:'error', signal:AbortSignal.timeout(9000)
  })
  if (result.status === 401 || result.status === 429) {
    paired(false)
    throw Error(result.status === 429 ? 'Thử lại sau 30 giây.' : 'Kiểm tra lại mã PIN.')
  }
  if (result.status === 409) throw Error('TV đang bận hoặc bị khóa.')
  if (result.status === 502) throw Error('Không kết nối được TV. Hãy kiểm tra địa chỉ và mở Web Cast.')
  const data = await result.json()
  if (!data.ok) throw Error(act === 'tabs' ? 'Kiểm tra URL và số tab trống trên TV.' : 'Không nhận được phản hồi hợp lệ từ TV.')
  return data
}
function fail(e) {statusText(e instanceof TypeError ? 'Kiểm tra Wi-Fi, địa chỉ TV và quyền kết nối mạng nội bộ.' : e.message, true)}
for (const id of ['pin','host']) el(id).oninput = () => {paired(false);statusText('Nhấn Kết nối để ghép lại.')}
el('pair').onclick = async () => {
  try {
    const tv = el('host').value.trim().replace(/^http:\/\//,'').replace(/\/$/,'')
    const ip = tv.split(':')[0]
    if (!/^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(ip) ||
        !/^\d{1,3}(\.\d{1,3}){3}:(876[5-9]|877[0-5])$/.test(tv) || new URL('http://'+tv).hostname !== ip ||
        !/^\d{6}$/.test(el('pin').value)) throw Error('Nhập IP:cổng của TV và PIN 6 chữ số.')
    if (extension && !await chrome.permissions.request({origins:['http://'+ip+'/*']})) throw Error('Cần quyền kết nối tới địa chỉ TV.')
    endpoint = tv
    pin = el('pin').value
    statusText('Đang ghép nối…')
    await request('ping')
    paired(true)
    statusText('Đã kết nối với TV · ' + tv)
  } catch(e) { paired(false); fail(e) }
}
if (extension) {
  el('select').hidden = false
  el('select').onclick = async () => {
    if (!await chrome.permissions.request({permissions:['tabs']})) return statusText('Bạn vẫn có thể dán liên kết.',true)
    const box = el('list')
    box.replaceChildren()
    box.hidden = false
    for (const tab of await chrome.tabs.query({currentWindow:true})) {
      if (tab.incognito || !/^https?:\/\//.test(tab.url)) continue
      const check = document.createElement('input'), row = document.createElement('label')
      check.type = 'checkbox'
      check.value = tab.url
      row.append(check, (tab.title || '') + ' · ' + new URL(tab.url).hostname)
      box.append(row)
    }
    if (!box.childElementCount) box.textContent = 'Không có tab web nào khác trong cửa sổ này.'
  }
}
el('send').onclick = () => sendGroup('tabs')
el('split').onclick = () => sendGroup('split')
async function sendGroup(action) {
  try {
    const checked = Array.from(document.querySelectorAll('#list input:checked'), x => x.value)
    const links = [...new Set([...checked, ...el('urls').value.split(/\r?\n/).map(s => s.trim()).filter(Boolean)])]
    if (!links.length || links.length > 8) throw Error('Chọn từ 1 đến 8 trang.')
    const urls = links.map(s => {
      const u = URL.parse(s)
      if (!u || !/^https?:$/.test(u.protocol) || u.username || u.password || u.href.length > 2000) throw Error('Chỉ gửi liên kết web HTTP hoặc HTTPS hợp lệ.')
      return u.href
    })
    if (action === 'split' && new Set(urls).size !== 2) throw Error('Chọn đúng hai trang khác nhau.')
    await request(action,urls.join('\n'))
    statusText('Đã gửi ' + urls.length + ' trang lên TV.')
  } catch(e) { fail(e) }
}
function stop() {
  if (!current) return
  const { stream, pc } = current
  current = null
  clearTimeout(timeout)
  stream.getTracks().forEach(t => t.stop())
  pc.close()
  el('share').hidden = false
  el('stop').hidden = true
  for (const id of ['send','split','pair','host','pin']) el(id).disabled = false
  statusText('Đã dừng chiếu.')
}
el('stop').onclick = stop
window.addEventListener('pagehide',stop)
async function project(stream) {
  const track = stream.getVideoTracks()[0]
  const pc = new RTCPeerConnection({iceServers:[]})
  current = {stream,pc}
  track.onended = stop
  for (const id of ['send','split','pair','host','pin']) el(id).disabled = true
  el('share').hidden = true
  el('stop').hidden = false
  statusText('Đang thiết lập đường truyền…')
  timeout = setTimeout(() => {stop();statusText('TV không nhận được hình. Kiểm tra kết nối.',true)},22000)
  pc.onconnectionstatechange = () => {
    if (current?.pc !== pc) return
    if (pc.connectionState === 'connected') {
      clearTimeout(timeout)
      statusText('Đang chiếu trực tiếp · Giữ trang này mở.')
    } else if (['failed','disconnected','closed'].includes(pc.connectionState)) stop()
  }
  pc.addTransceiver(track,{direction:'sendonly',streams:[stream]})
  await pc.setLocalDescription(await pc.createOffer())
  if (pc.iceGatheringState !== 'complete') await new Promise(resolve => {
    const timer = setTimeout(resolve,3000)
    pc.onicegatheringstatechange = () => {if(pc.iceGatheringState === 'complete'){clearTimeout(timer);resolve()}}
  })
  if (current?.pc !== pc) return
  const zip = new Blob([pc.localDescription.sdp]).stream().pipeThrough(new CompressionStream('gzip'))
  const packed = btoa(String.fromCharCode(...new Uint8Array(await new Response(zip).arrayBuffer())))
    .replaceAll('+','-').replaceAll('/','_').replace(/=+$/,'')
  if (current?.pc !== pc) return
  const data = await request('cast',packed)
  if (current?.pc === pc) await pc.setRemoteDescription({type:'answer',sdp:data.answer})
}
el('share').onclick = async () => {
  try {
    const stream = await navigator.mediaDevices.getDisplayMedia({
      video:{width:{ideal:1920},height:{ideal:1080},frameRate:{ideal:30}},audio:false,
      selfBrowserSurface:'exclude',monitorTypeSurfaces:'exclude',surfaceSwitching:'include'
    })
    if (stream.getVideoTracks()[0].getSettings().displaySurface !== 'browser') {
      stream.getTracks().forEach(t => t.stop())
      throw Error('Hãy chọn một tab trình duyệt.')
    }
    await project(stream)
  } catch(e) {
    stop()
    if (e.name === 'NotAllowedError') statusText('Đã hủy chọn tab.')
    else fail(e)
  }
}
