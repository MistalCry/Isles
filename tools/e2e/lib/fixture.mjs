import { execFileSync } from 'node:child_process'

export function required(key) {
  const value = process.env[key]
  if (!value?.trim()) throw new Error('Missing ' + key + ' for isolated test. See tools/e2e/README.md')
  return value
}

// Validate targets before any HTTP mutation, even if a caller handles SQL failures as skipped assertions.
export function fixtureDatabase() {
  const base = new URL(required('BASE_URL'))
  const host = required('E2E_DB_HOST')
  const port = required('E2E_DB_PORT')
  const user = required('E2E_DB_USERNAME')
  const password = required('E2E_DB_PASSWORD')
  const database = required('E2E_DB_NAME')
  if (
    !['127.0.0.1', 'localhost', '[::1]'].includes(base.hostname) ||
    !['127.0.0.1', 'localhost', '::1'].includes(host) ||
    !/^[a-zA-Z0-9_]+_(test|review|e2e)$/.test(database) ||
    !/^[1-9][0-9]{0,4}$/.test(port) ||
    Number(port) > 65535
  ) {
    throw new Error('Use a loopback API and disposable local MySQL database ending in _test, _review or _e2e')
  }

  return (sql) =>
    execFileSync(
      'mysql',
      [
        '--no-defaults',
        '--protocol=TCP',
        '-h',
        host,
        '-P',
        port,
        '-u',
        user,
        '--default-character-set=utf8mb4',
        '-N',
        '-B',
        database,
      ],
      { encoding: 'utf8', input: sql, env: { ...process.env, MYSQL_PWD: password }, stdio: ['pipe', 'pipe', 'pipe'] },
    )
}
