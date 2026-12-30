#!/usr/bin/env node
// 仅在隔离库运行。已有视觉默认时拒绝执行，避免覆盖配置。
import assert from 'node:assert/strict'
import { createServer } from 'node:http'

const { BASE_URL, MOCK_URL, ADMIN_USERNAME, ADMIN_PASSWORD } = process.env
for (const url of [BASE_URL, MOCK_URL]) assert.equal(new URL(url).hostname, '127.0.0.1')
const ids = []
const conversations = []
let token
async function api(path, body, method = body ? 'POST' : 'GET') {
  const response = await fetch(BASE_URL + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
    body: body && JSON.stringify(body),
  })
  const text = await response.text()
  assert(response.ok, method + ' ' + path + ' returned ' + response.status)
  if (!text) return
  if (response.headers.get('content-type')?.includes('event-stream')) {
    const events = text.split(/\r?\n\r?\n/).filter(line => line.includes('data:'))
      .map(line => JSON.parse(line.split('data:')[1].trim()))
    assert.equal(events.at(-1).status, 'COMPLETED')
    return events.filter(e => e.model && e.messageId)
  }
  return JSON.parse(text)
}

async function model(model, visionEnabled, isVisionDefault, baseUrl = MOCK_URL + '/v1') {
  const saved = await api('/admin/ai/models', {
    name: model + '-' + Date.now(), model, baseUrl, apiKey: '', visionEnabled, isVisionDefault,
    thinkingMode: 'NONE', reasoningEnabled: false, isDefault: false, enabled: true,
    toolCallEnabled: false, timeoutSeconds: 15, maxTokens: 512,
  })
  ids.push(saved.id)
  return saved
}

let failedAttempts = 0
const offline = createServer((req, res) => {
  failedAttempts++
  req.resume()
  res.writeHead(503).end('offline')
})
await new Promise(resolve => offline.listen(0, '127.0.0.1', resolve))
try {
  token = (await api('/auth/login', { username: ADMIN_USERNAME, password: ADMIN_PASSWORD })).accessToken
  const before = await api('/admin/ai/models')
  assert(!(before.items ?? before).some(m => m.isVisionDefault), '请使用未设置视觉兜底的测试库')
  const text = await model('mock-chat', false, false)
  const backup = await model('mock-vision', true, true)
  assert.equal(backup.isVisionDefault, true)
  const local = await model('mock-offline', true, false, 'http://127.0.0.1:' + offline.address().port + '/v1')
  const imageUrls = ['data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=']
  const { id } = await api('/ai/conversations', { scope: 'GLOBAL', modelConfigId: text.id, title: 'Vision test' })
  conversations.push(id)
  const path = '/ai/conversations/' + id
  const send = (data) => api(path + '/messages/stream', { content: 'test', deepThinking: false, ...data })
  assert.deepEqual((await send({})).map(m => m.model), [text.model])
  const direct = await send({ imageUrls })
  assert.equal(direct[0].model, backup.model)
  assert(direct[0].notice)
  const retry = await send({ modelConfigId: local.id, imageUrls })
  assert(failedAttempts > 0)
  assert.deepEqual(retry.map(m => m.model), [local.model, backup.model])
  assert.equal(retry[0].messageId, retry[1].messageId)
  const { items } = await api(path + '/messages?limit=20')
  const saved = items.filter(m => m.id === retry[1].messageId)
  assert.equal(saved.length, 1)
  assert.equal(saved[0].model, backup.model)
  const again = await api(path + '/regenerate', { modelConfigId: text.id })
  assert.equal(again[0].model, backup.model)
  const user = items.filter(m => m.role === 'USER').at(-1)
  const edit = await api('/ai/messages/' + user.id + '/edit-stream', { content: 'edit', modelConfigId: text.id })
  assert.equal(edit[0].model, backup.model)
  console.log('PASS text, image, upstream failure, one stored answer, regenerate, edit')
} finally {
  offline.close()
  for (const id of conversations) await api('/ai/conversations/' + id, null, 'DELETE')
  for (const id of ids.reverse()) await api('/admin/ai/models/' + id, null, 'DELETE')
}
