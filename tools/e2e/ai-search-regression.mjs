#!/usr/bin/env node
// Run only against a disposable local database. Uses the WSL service and a model with no key.
import assert from 'node:assert/strict'

const { BASE_URL, MOCK_URL, ADMIN_USERNAME, ADMIN_PASSWORD } = process.env
for (const url of [BASE_URL, MOCK_URL]) assert.equal(new URL(url).hostname, '127.0.0.1')
assert.equal(process.env.E2E_DB_NAME, 'isles_review')
let token, conversation
const ids = []
const restore = []
async function api(path, body, method = body ? 'POST' : 'GET') {
  const res = await fetch(BASE_URL + path, {
    method, body: body && JSON.stringify(body),
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
  })
  const data = await res.text()
  assert(res.ok, method + ' ' + path + ' ' + res.status)
  if (res.headers.get('content-type')?.includes('event-stream')) return data
  return data && JSON.parse(data)
}
async function add(model, extra) {
  const saved = await api('/admin/ai/models', {
    model, name: model + Date.now(), baseUrl: MOCK_URL + '/v1', apiKey: '', visionEnabled: false,
    thinkingMode: 'NONE', reasoningEnabled: false, isDefault: false, enabled: true,
    toolCallEnabled: false, timeoutSeconds: 20, ...extra,
  })
  ids.push(saved.id)
  return saved
}
try {
  token = (await api('/auth/login', { username: ADMIN_USERNAME, password: ADMIN_PASSWORD })).accessToken
  const models = await api('/admin/ai/models')
  assert(!(models.items ?? models).some(m => m.isSearchDefault))
  const items = (await api('/admin/config')).groups.flatMap(g => g.items)
  const before = await api('/admin/ai/search/usage')
  const config = {
    provider: 'AUTO', baseUrl: process.env.SEARX_URL || 'http://127.0.0.1:8888', engines: '360search,bing', timeoutSeconds: '12',
    paidDaily: String(before.totals.today + 1), perActor: '100', monthlyYuan: '10',
  }
  for (const [key, value] of Object.entries(config)) {
    const row = items.find(i => i.key === 'agent.search.' + key)
    const path = '/admin/config/' + row.key
    restore.push(() => row.overridden ? api(path, { value: String(row.value) }, 'PUT') : api(path + '/reset', {}))
    await api(path, { value }, 'PUT')
  }
  const mock = await add('mock-chat')
  assert.equal(mock.maxTokens, 8192)
  const flash = await add('no-key-test', {
    nativeSearch: true, isSearchDefault: true, searchStrategy: 'turbo', baseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
  })
  assert.equal(flash.isSearchDefault, true)
  const test = (query, modelConfigId) => api('/admin/ai/search/test', { query, modelConfigId })
  const query = 'Minecraft wiki  game'
  const result = await test(query, mock.id)
  console.log(result.route, result.reason, result.results.length)
  assert.equal(result.route, 'SEARXNG')
  assert.equal(result.reason, 'ERROR')
  assert.equal((await test(query.trim(), mock.id)).route, 'CACHE')
  const limited = await test('我的世界 最新版本', flash.id)
  assert.equal(limited.reason, 'BUDGET')
  assert.equal(limited.route, 'SEARXNG')
  conversation = (await api('/ai/conversations', { scope: 'GLOBAL', modelConfigId: mock.id, title: 'Search' })).id
  const stream = await api('/ai/conversations/' + conversation + '/messages/stream', {
    content: '联网搜索 Minecraft', deepThinking: false,
  })
  assert.match(stream, /"status":"COMPLETED"/)
  assert.match(stream, /"id":"web-/)
  assert.match(stream, /"model":"mock-chat"/)
  const after = await api('/admin/ai/search/usage')
  assert.equal(after.totals.today, before.totals.today + 1)
  assert.equal(after.totals.milli, before.totals.milli + 3)
  assert(after.recent.some(row => row.route === 'DEFAULT' && row.outcome === 'ERROR'))
  console.log('PASS default model, SearXNG fallback, cache, budget, chat sources and ledger')
} finally {
  if (conversation) await api('/ai/conversations/' + conversation, null, 'DELETE')
  for (const id of ids) await api('/admin/ai/models/' + id, null, 'DELETE')
  for (const reset of restore.reverse()) await reset()
}
