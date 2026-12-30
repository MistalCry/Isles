import assert from 'node:assert/strict'
import { fixtureDatabase } from '../e2e/lib/fixture.mjs'
import { randomUUID } from 'node:crypto'

// Writes 10,000 synthetic posts. Run only on a disposable instance.
assert.equal(process.env.ISLES_DISPOSABLE_PERF, '1')
// 只允许一次性测试库：isles_review 或本地约定的 my_social_channel_test。
assert.ok(
  ['isles_review', 'my_social_channel_test'].includes(process.env.E2E_DB_NAME),
  'E2E_DB_NAME must be isles_review or my_social_channel_test',
)
const execute = fixtureDatabase()
const sql = (input) => execute(input).trim()
const base = process.env.BASE_URL
let token
async function api(path, body, status = 200, method = body ? 'POST' : 'GET') {
  const result = await fetch(base + path, {
    method,
    redirect: 'error',
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
    body: body && JSON.stringify(body),
  })
  const text = await result.text()
  assert.equal(result.status, status, path + ' ' + result.status)
  return text && JSON.parse(text)
}
const marker = randomUUID().replaceAll('-', '').slice(0, 12)
const credentials = { username: 'load' + marker, password: 'Test9' + randomUUID() }
await api('/auth/register', credentials, 201)
const session = await api('/auth/login', credentials)
token = session.accessToken
const uid = session.user.id
const channel = await api(
  '/channels',
  { name: 'Fixture ' + marker, avatarUrl: '/uploads/default-avatar.png', type: 'PUBLIC' },
  201,
)
const cid = channel.id
const path = '/channels/' + cid
const bid = (await api(path + '/boards')).items[0].id
for (const id of [uid, cid, bid]) assert.match(id, /^[0-9A-Z]{26}$/)
try {
  assert.equal(sql("SELECT owner_id FROM channels WHERE id='" + cid + "'"), uid, 'API and DB must match')
  sql(`
  SET @yesterday = DATE(UTC_TIMESTAMP() + INTERVAL 8 HOUR) - INTERVAL 1 DAY;
  INSERT INTO channel_audit_logs (id,channel_id,actor_id,action,target_type,target_id,created_at)
  VALUES ('${marker}00000000000001','${cid}','${uid}','member.join','MEMBER','${uid}',@yesterday - INTERVAL 7 DAY),
         ('${marker}00000000000002','${cid}','${uid}','member.leave','MEMBER','${uid}',@yesterday - INTERVAL 2 DAY),
         ('${marker}00000000000003','${cid}','${uid}','member.join','MEMBER','${uid}',@yesterday - INTERVAL 1 DAY);
  INSERT INTO channel_view_logs (id,channel_id,user_id,created_at)
  VALUES ('${marker}00000000000004','${cid}','${uid}',@yesterday),('${marker}00000000000005','${cid}','${uid}',@yesterday);
  INSERT INTO ai_task_logs (id,channel_id,task_type,frequency_key,status,finished_at)
  VALUES ('${marker}00000000000006','${cid}','AUTO_POST','a','SUCCESS',@yesterday),
         ('${marker}00000000000007','${cid}','AUTO_POST','b','FAILED',@yesterday),
         ('${marker}00000000000008','${cid}','AUTO_POST','c','SKIPPED',@yesterday);
  SET SESSION cte_max_recursion_depth = 10001;
  INSERT INTO posts (id,channel_id,board_id,author_id,title,content)
  WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<10000)
  SELECT CONCAT('01',UPPER('${marker}'),LPAD(n,12,'0')),'${cid}','${bid}','${uid}',CONCAT('search${marker} ',n),REPEAT('hello ',20) FROM seq;
  `)
  assert.equal(sql("SELECT COUNT(*) FROM posts WHERE channel_id='" + cid + "'"), '10000')
  if (process.env.ISLES_PERF_SKIP_STATS !== '1') {
    const members = await api(path + '/stats/members?days=7')
    assert.deepEqual(members.retention, { day1Eligible: 2, day1Returned: 1, day7Eligible: 1, day7Returned: 1 })
    assert.deepEqual(members.assistant, { successful: 1, completed: 2, posts: 0, interactions: 0 })
    console.log('PASS 7-day window, two cohorts, duplicate visits, skipped task excluded')
  } else {
    console.log('SKIP stats assertions (ISLES_PERF_SKIP_STATS=1)')
  }
  const keyword = 'search' + marker
  const q = encodeURIComponent(keyword)
  const rareQ = encodeURIComponent(keyword + ' 10000')
  const zeroQ = encodeURIComponent('zzz_nohit_' + marker)
  const search = '/search?q=' + q + '&type=post&limit=20'
  const searchLatest = '/search?q=' + q + '&type=post&sort=latest&limit=20'
  const searchRare = '/search?q=' + rareQ + '&type=post&limit=20'
  const searchZero = '/search?q=' + zeroQ + '&type=post&limit=20'
  const searchDeep = '/search?q=' + q + '&type=post&limit=20&cursor=o%3A5000'
  const searchChannel = path + '/search?q=' + q + '&limit=20'
  const searchChannelLatest = path + '/search?q=' + q + '&sort=latest&limit=20'
  const searchAll = '/search?q=' + q + '&type=all&limit=20'
  const searchChannels = '/search?q=Fixture&type=channel&limit=20'
  assert.equal((await api(search)).items.length, 20)
  assert.equal((await api(searchLatest)).items.length, 20)
  assert.equal((await api(searchRare)).items.length, 1)
  assert.equal((await api(searchZero)).items.length, 0)
  assert.equal((await api(searchDeep)).items.length, 20)
  assert.equal((await api(searchChannel)).items.length, 20)
  assert.equal((await api(searchChannelLatest)).items.length, 20)
  assert.equal((await api(searchAll)).items.length, 20)
  assert.equal((await api(searchChannels)).items.length, 1)
  for (const [metric, request] of [
    ['list', () => api(path + '/posts?limit=20')],
    ['search-relevance-common', () => api(search)],
    ['search-latest-common', () => api(searchLatest)],
    ['search-relevance-rare', () => api(searchRare)],
    ['search-zero-hit', () => api(searchZero)],
    ['search-relevance-deep-o5000', () => api(searchDeep)],
    ['search-channel-relevance', () => api(searchChannel)],
    ['search-channel-latest', () => api(searchChannelLatest)],
    ['search-all-common', () => api(searchAll)],
    ['search-channels', () => api(searchChannels)],
    ['suggest', () => api('/search/suggest?q=sea')],
    [
      'post',
      () => api(path + '/posts', { boardId: bid, content: 'test ' + randomUUID(), contentFormat: 'PLAIN' }, 201),
    ],
  ]) {
    const times = []
    for (let i = 0; i < 55; i++) {
      const start = performance.now()
      await request()
      if (i >= 5) times.push(performance.now() - start)
    }
    times.sort((a, b) => a - b)
    console.log(metric, 'n=50 p50=' + times[24].toFixed(1) + ' p95=' + times[47].toFixed(1) + ' ms')
  }
} finally {
  await api(path + '/dissolve', {}, 204)
}
