#!/usr/bin/env node
// 仅对隔离库运行。注销只使用本脚本新注册的临时用户。
import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'

const { BASE_URL, ADMIN_USERNAME, ADMIN_PASSWORD, E2E_DB_NAME } = process.env
assert.equal(E2E_DB_NAME, 'isles_review')
assert.equal(new URL(BASE_URL).hostname, '127.0.0.1')
const password = 'Test9_' + randomUUID()
async function request(path, token, body, status = 200, method = body ? 'POST' : 'GET') {
  const response = await fetch(BASE_URL + path, {
    method, body: body ? JSON.stringify(body) : undefined,
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
  })
  assert.equal(response.status, status, method + ' ' + path + ' unexpected status ' + response.status)
  const text = await response.text()
  if (response.headers.get('content-type')?.startsWith('application/x-ndjson')) {
    assert.match(response.headers.get('cache-control'), /no-store/)
    assert.match(response.headers.get('content-disposition'), /attachment/)
    return text.trim().split('\n').map(line => JSON.parse(line))
  }
  if (path.endsWith('/close') && status === 204) assert.match(response.headers.get('set-cookie'), /max-age=0/i)
  return text ? JSON.parse(text) : null
}
async function create() {
  const username = 'qa' + randomUUID().slice(0, 8)
  await request('/auth/register', null, { username, password }, 201)
  const session = await request('/auth/login', null, { username, password })
  return { token: session.accessToken, id: session.user.id, username }
}

const admin = await request('/auth/login', null, { username: ADMIN_USERNAME, password: ADMIN_PASSWORD })
const operator = admin.accessToken
const self = admin.user.id
const { token, id, username } = await create()
const other = await create()
const ban = { type: 'BAN', reason: 'QA temporary penalty', durationHours: 1 }
assert.equal((await request('/admin/users/' + self + '/penalties', operator, ban, 422)).error.code, 'BUSINESS_RULE_VIOLATION')
assert.equal((await request('/admin/admins', operator, { userId: self, role: 'VIEWER' }, 403)).error.code, 'ADMIN_SELF_REVOKE_FORBIDDEN')
assert.equal((await request('/admin/admins/' + self, operator, { role: 'MODERATOR' }, 403, 'PUT')).error.code, 'ADMIN_SELF_REVOKE_FORBIDDEN')
const target = '/admin/users/' + id + '/penalties'
const penalty = await request(target, operator, ban, 201)
await request('/auth/me', token, null, 401)
await request('/admin/penalties/' + penalty.id + '/revoke', operator, {})
await request(target, operator, { ...ban, durationHours: 0 }, 201)
await request('/auth/login', null, { username, password })
console.log('PASS role changes, penalties, immediate session check and expiry')
const channel = await request('/channels', token, {
  name: username, avatarUrl: '/uploads/default-avatar.png', type: 'PUBLIC',
}, 201)
try {
  const path = '/channels/' + channel.id
  const board = (await request(path + '/boards', token)).items[0]
  const post = await request(path + '/posts', token, { boardId: board.id, content: '我的帖子', contentFormat: 'PLAIN' }, 201)
  await request('/posts/' + post.id + '/comments', token, { content: '我的评论' }, 201)
  const dm = await request('/dm/conversations', token, { userId: other.id })
  const messages = '/dm/conversations/' + dm.id + '/messages'
  await request(messages, token, { type: 'TEXT', content: 'outgoing' }, 201)
  await request(messages, other.token, { type: 'TEXT', content: 'incoming' }, 201)
  for (const operation of ['export', 'close']) {
    const error = await request('/users/me/' + operation, token, { password: 'wrong' }, 400)
    assert.equal(error.error.code, 'VALIDATION_ERROR')
  }
  const rows = await request('/users/me/export', token, { password })
  assert.deepEqual(rows.map(r => r.kind), ['profile', 'post', 'comment', 'sentMessage'])
  assert.equal(rows[3].data.content, 'outgoing')
  assert.equal(rows[1].data.content, '我的帖子')
  assert.doesNotMatch(JSON.stringify(rows), /incoming|password|token/i)
  await request('/users/me/close', token, { password }, 422)
  console.log('PASS private export, password check, channel owner protection')
} finally {
  await request('/channels/' + channel.id + '/dissolve', token, {}, 204)
}
await request('/users/me/close', token, { password }, 204)
await request('/auth/me', token, null, 401)
await request('/auth/login', null, { username, password }, 401)
await request('/users/' + id, null, null, 404)
await request('/users/me/close', other.token, { password }, 204)
console.log('PASS account closure, cookie, old token, profile access')
