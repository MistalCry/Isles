// Build a paired backend jar + frontend candidate, then atomically publish the frontend.
// Usage:
//   node tools/dev/build-release.mjs                 build backend jar + frontend, publish
//   node tools/dev/build-release.mjs --frontend-only rebuild/publish frontend against the existing jar
import { createHash } from 'node:crypto'
import { execSync } from 'node:child_process'
import { existsSync, readFileSync, statSync, writeFileSync } from 'node:fs'
import { join, relative } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = fileURLToPath(new URL('../../', import.meta.url))
const frontendOnly = process.argv.includes('--frontend-only')
const jar = join(root, 'backend', 'target', 'isles-backend-0.1.0-SNAPSHOT.jar')
const sha = bytes => createHash('sha256').update(bytes).digest('hex')

function run(command, cwd, env = process.env) {
  console.log('>', command)
  execSync(command, { cwd, env, stdio: 'inherit', shell: true })
}

if (!frontendOnly) {
  run('mvn -B -DskipTests package', join(root, 'backend'))
}
if (!existsSync(jar)) {
  throw new Error('Missing backend jar: ' + jar + '. Run without --frontend-only first.')
}
const backendSha256 = sha(readFileSync(jar))
console.log('Backend jar:', relative(root, jar), backendSha256)

const env = {
  ...process.env,
  ISLES_BACKEND_SHA256: backendSha256,
  ISLES_BACKEND_JAR: jar,
}
if (!existsSync(join(root, 'frontend', 'node_modules'))) {
  run('pnpm install', join(root, 'frontend'), env)
}
run('pnpm run build:candidate', join(root, 'frontend'), env)
run('node tools/dev/publish-preview.mjs publish', root, env)

const candidate = JSON.parse(readFileSync(join(root, '.run', 'preview-candidate', 'build.json'), 'utf8'))
const release = {
  ...candidate,
  backendJar: relative(root, jar).replaceAll('\\', '/'),
  backendBuiltAt: statSync(jar).mtime.toISOString(),
  publishedAt: new Date().toISOString(),
}
writeFileSync(join(root, '.run', 'release.json'), JSON.stringify(release, null, 2) + '\n')
console.log('Release:', JSON.stringify(release, null, 2))
