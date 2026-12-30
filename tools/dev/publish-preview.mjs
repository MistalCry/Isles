// Publish a built candidate without emptying a running preview's assets directory.
import assert from 'node:assert/strict'
import { createHash, randomUUID } from 'node:crypto'
import { copyFileSync, existsSync, mkdirSync, readFileSync, readdirSync, renameSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { execFileSync } from 'node:child_process'

const root = fileURLToPath(new URL('../../', import.meta.url))
const live = join(root, '.run', 'public-dist')
const candidate = join(root, '.run', 'preview-candidate')
const sha = bytes => createHash('sha256').update(bytes).digest('hex')
const [mode, origin] = process.argv.slice(2)

function readBuild(dir) {
  const info = JSON.parse(readFileSync(join(dir, 'build.json'), 'utf8'))
  assert.match(info.entry, /^\/assets\/[\w.-]+\.js$/)
  assert.equal(sha(readFileSync(join(dir, info.entry))), info.sha256, 'Entry digest mismatch')
  checkHtml(readFileSync(join(dir, 'index.html'), 'utf8'), info)
  return info
}

function checkHtml(html, info) {
  assert.ok(html.includes('name="isles-build" content="' + info.id + '"'), 'Wrong HTML release')
  assert.ok(html.includes('src="' + info.entry + '"'), 'Wrong entry script')
}

function copy(dir, relative = '') {
  for (const item of readdirSync(dir, { withFileTypes: true })) {
    const path = join(relative, item.name)
    if (item.isDirectory()) copy(join(dir, item.name), path)
    else if (item.isFile() && path !== 'index.html' && path !== 'build.json') publishFile(path)
  }
}

function publishFile(name) {
  const to = join(live, name)
  mkdirSync(dirname(to), { recursive: true })
  const tmp = to + '.' + randomUUID() + '.tmp'
  copyFileSync(join(candidate, name), tmp)
  renameSync(tmp, to)
}

if (mode === 'publish') {
  const info = readBuild(candidate)
  if (info.backendSha256) {
    assert.ok(process.env.ISLES_BACKEND_JAR, 'Missing paired backend jar')
    assert.equal(sha(readFileSync(resolve(process.env.ISLES_BACKEND_JAR))), info.backendSha256)
  }
  copy(candidate)
  publishFile('build.json')
  publishFile('index.html')
  assert.equal(readBuild(live).id, info.id)
  console.log('Published', info)
} else if (mode === 'verify') {
  const info = readBuild(live)
  const url = new URL(origin)
  assert.ok(url.protocol === 'https:' || url.hostname === '127.0.0.1')
  const proxy = process.env.ISLES_VERIFY_PROXY
  const get = path => {
    const args = ['-fsS', '--compressed', '--retry', '2', '--max-time', '70']
    // 本机到 Cloudflare 边缘偶发 TLS 握手失败；仅在公网校验时允许走显式配置的代理。
    if (proxy && url.protocol === 'https:') args.push('-x', proxy)
    args.push(new URL(path, url).href)
    return execFileSync(process.platform === 'win32' ? 'curl.exe' : 'curl', args, { maxBuffer: 5 * 1024 * 1024 })
  }
  assert.deepEqual(JSON.parse(get('/build.json').toString()), info, 'Remote metadata mismatch')
  for (const path of ['/', '/login', '/feed', '/ai']) checkHtml(get(path).toString(), info)
  assert.equal(sha(get(info.entry)), info.sha256, 'Remote JS content mismatch')
  console.log('Verified', url.origin, info)
} else if (mode === 'check') {
  assert.ok(existsSync(candidate))
  console.log('Candidate', readBuild(candidate))
} else if (mode === 'show') {
  console.log(JSON.stringify(readBuild(live), null, 2))
} else if (mode === 'brief') {
  const info = readBuild(live)
  console.log(
    `Release ${info.id} builtAt=${info.builtAt} commit=${info.commit} dirty=${info.dirty}` +
      ` backend=${info.backendSha256 ? info.backendSha256.slice(0, 12) : 'n/a'}`,
  )
} else throw new Error('Expected check, publish, show, brief or verify <origin>')
