#!/usr/bin/env node
/**
 * 「群岛 Isles」演示数据 · 第二阶段扩展种子脚本（Node 20+ ESM，使用全局 fetch）。
 *
 * 用法（在仓库根目录）：
 *   node tools/demo/expansion/seed-expansion.mjs
 *
 * 设计：
 * - 复用第一阶段 .run/demo-seed-manifest.json 中 8 个演示用户的 ID 与登录态；
 * - 新增 21 个虚构用户、7 个公开频道、28 个板块、57 条成员关系、70 条帖子、
 *   评论/回复、帖子点赞、评论点赞、20 对双向好友 + 3 条待处理申请；热词不再预置（来自真实搜索日志）；
 * - 所有业务数据经真实 API 创建；创建后按清单 ID 精确回填时间、浏览量、分享数，
 *   对齐帖子/评论 ULID，并回填通知/审计日志时间；
 * - 只新增，不删除；不修改第一阶段 5 个频道及其帖子/评论；
 * - 幂等：成功后再次运行会检测到清单 complete=true 并直接退出。
 *
 * 可选环境变量：
 *   ISLES_API_BASE        默认 http://127.0.0.1:8081/api/v1
 *   ISLES_DB_NAME         默认 my_social_channel
 *   ISLES_MYSQL_EXE       默认 C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe
 *   ISLES_DEMO_PASSWORD   默认使用 personas.mjs 中的演示密码
 */
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import {
  EXPANSION_PASSWORD,
  NEW_USERS,
  NEW_CHANNELS,
  FRIENDSHIPS,
  PENDING_REQUESTS,
  HOT_KEYWORDS,
  CHANNEL_MEMBER_KEYS,
  CHANNEL_POST_TARGETS,
} from './personas.mjs';
import { POSTS } from './index.mjs';
import { POSTS as PHASE1_POSTS } from '../content.mjs';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '..', '..', '..');
const RUN_DIR = path.join(ROOT, '.run');
const PHASE1_MANIFEST_PATH = path.join(RUN_DIR, 'demo-seed-manifest.json');
const MANIFEST_PATH = path.join(RUN_DIR, 'demo-seed-expansion-manifest.json');
const BACKFILL_SQL_PATH = path.join(RUN_DIR, 'demo-seed-expansion-backfill.sql');
const ALIGN_SQL_PATH = path.join(RUN_DIR, 'demo-seed-expansion-align-ids.sql');
const LOG_PATH = path.join(RUN_DIR, 'demo-seed-expansion.log');

const API_BASE = (process.env.ISLES_API_BASE || 'http://127.0.0.1:8081/api/v1').replace(/\/+$/, '');
const PASSWORD = process.env.ISLES_DEMO_PASSWORD || EXPANSION_PASSWORD;
const MYSQL_EXE =
  process.env.ISLES_MYSQL_EXE || 'C:\\Program Files\\MySQL\\MySQL Server 8.0\\bin\\mysql.exe';
const DB_NAME = process.env.ISLES_DB_NAME || 'my_social_channel';

if (!fs.existsSync(PHASE1_MANIFEST_PATH)) {
  throw new Error(`找不到第一阶段清单 ${PHASE1_MANIFEST_PATH}，请先运行 tools/demo/seed.mjs`);
}
const phase1 = JSON.parse(fs.readFileSync(PHASE1_MANIFEST_PATH, 'utf8'));
if (phase1.complete !== true) {
  throw new Error('第一阶段清单 complete 不为 true，请先完成 tools/demo/seed.mjs');
}

const PHASE1_USERS = phase1.users || {};
const PHASE1_USER_KEYS = Object.keys(PHASE1_USERS);
const PHASE1_CHANNEL_KEYS = Object.keys(phase1.channels || {});
const PHASE1_POST_IDS = Object.values(phase1.posts || {}).map((p) => p.id);

const CHANNEL_BY_KEY = new Map(NEW_CHANNELS.map((c) => [c.key, c]));
const NEW_USER_BY_KEY = new Map(NEW_USERS.map((u) => [u.key, u]));
const USER_BY_KEY = new Map([
  ...PHASE1_USER_KEYS.map((k) => [k, { key: k, ...PHASE1_USERS[k] }]),
  ...NEW_USERS.map((u) => [u.key, u]),
]);
const ALL_USER_KEYS = [...USER_BY_KEY.keys()];

// ───────────────────────── 基础工具 ─────────────────────────
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
const stripWs = (s) => s.replace(/\s+/g, '');
const cjkCount = (s) => (s.match(/[\u4e00-\u9fff]/g) || []).length;
const iso = (ms) => new Date(ms).toISOString();
const sqlDate = (value) => new Date(value).toISOString().slice(0, 23).replace('T', ' ');
const sqlStr = (value) => `'${String(value).replace(/\\/g, '\\\\').replace(/'/g, "''")}'`;
const byKey = (list, key) => list.find((x) => x.key === key);

const logLines = [];
function log(message) {
  const line = `[expansion ${new Date().toISOString().slice(11, 19)}] ${message}`;
  logLines.push(line);
  console.log(line);
}
function flushLog() {
  try {
    fs.mkdirSync(RUN_DIR, { recursive: true });
    fs.writeFileSync(LOG_PATH, logLines.join('\n') + '\n', 'utf8');
  } catch {
    /* 日志落盘失败不影响主流程 */
  }
}

function hashKey(str) {
  let h = 2166136261;
  for (let i = 0; i < str.length; i++) {
    h ^= str.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return h >>> 0;
}
function mulberry32(seed) {
  let a = seed >>> 0;
  return function next() {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const CROCKFORD = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';
function ulid(ms = Date.now()) {
  let time = '';
  let t = ms;
  for (let i = 0; i < 10; i++) {
    time = CROCKFORD[t % 32] + time;
    t = Math.floor(t / 32);
  }
  let rand = '';
  const bytes = crypto.randomBytes(16);
  for (let i = 0; i < 16; i++) rand += CROCKFORD[bytes[i] % 32];
  return time + rand;
}

// ───────────────────────── 数据库 CLI ─────────────────────────
function parseEnvFile(file) {
  const map = {};
  if (!fs.existsSync(file)) return map;
  const text = fs.readFileSync(file, 'utf8').replace(/^\uFEFF/, '');
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim();
    if (!line || line.startsWith('#')) continue;
    const idx = line.indexOf('=');
    if (idx <= 0) continue;
    const key = line.slice(0, idx).trim();
    let value = line.slice(idx + 1).trim();
    if (
      (value.startsWith('"') && value.endsWith('"')) ||
      (value.startsWith("'") && value.endsWith("'"))
    ) {
      value = value.slice(1, -1);
    }
    map[key] = value;
  }
  return map;
}

const envMap = parseEnvFile(path.join(ROOT, '.env.local'));
const DB_PASSWORD = process.env.ISLES_DB_PASSWORD || envMap.DB_PASSWORD;
const DB_USER = process.env.ISLES_DB_USERNAME || envMap.DB_USERNAME || 'isles_app';
let DB_HOST = '127.0.0.1';
let DB_PORT = '3306';
try {
  const dbUrl = envMap.DB_URL || '';
  const m = dbUrl.match(/^jdbc:mysql:\/\/([^:/?]+)(?::(\d+))?\//);
  if (m) {
    DB_HOST = m[1];
    DB_PORT = m[2] || '3306';
  }
} catch {
  /* 使用默认本机地址 */
}

function runMysql(sql, { raw = false } = {}) {
  if (!DB_PASSWORD) throw new Error('未在 .env.local 或环境变量中找到数据库密码，无法回填');
  const args = ['-h', DB_HOST, '-P', DB_PORT, '-u', DB_USER, '--default-character-set=utf8mb4'];
  if (raw) args.push('-N', '-B');
  args.push(DB_NAME);
  const result = spawnSync(MYSQL_EXE, args, {
    input: sql,
    env: { ...process.env, MYSQL_PWD: DB_PASSWORD },
    encoding: 'utf8',
    maxBuffer: 128 * 1024 * 1024,
    windowsHide: true,
  });
  if (result.error) throw result.error;
  if (result.status !== 0) {
    throw new Error(`mysql 执行失败（exit ${result.status}）：${(result.stderr || '').trim().slice(0, 1500)}`);
  }
  return (result.stdout || '').trim();
}

function rowsOf(sql) {
  const out = runMysql(sql, { raw: true });
  if (!out) return [];
  return out.split(/\r?\n/).map((line) => line.split('\t'));
}

// ───────────────────────── API 客户端 ─────────────────────────
class ApiError extends Error {
  constructor(method, pathname, status, code, message) {
    super(`${method} ${pathname} -> HTTP ${status} [${code}] ${message}`);
    this.method = method;
    this.pathname = pathname;
    this.status = status;
    this.code = code;
    this.apiMessage = message;
  }
}

async function api(method, pathname, { token, body, allowError = false } = {}) {
  const headers = { Accept: 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  let lastNetworkError = null;
  for (let attempt = 0; attempt < 4; attempt++) {
    let res;
    try {
      res = await fetch(API_BASE + pathname, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch (err) {
      lastNetworkError = err;
      if (attempt < 3) {
        await sleep(600 * (attempt + 1));
        continue;
      }
      throw new Error(`无法连接后端 ${API_BASE}（${err?.cause?.code || err?.message || err}）`);
    }
    const text = await res.text();
    let json = null;
    if (text) {
      try {
        json = JSON.parse(text);
      } catch {
        json = null;
      }
    }
    if (res.ok) return json;
    const code = json?.code || json?.error || `HTTP_${res.status}`;
    const message = json?.message || text.slice(0, 200);
    if ((res.status === 429 || res.status >= 500) && attempt < 3) {
      await sleep(900 * (attempt + 1));
      continue;
    }
    const err = new ApiError(method, pathname, res.status, code, message);
    if (allowError) return { __error: err };
    throw err;
  }
  throw new Error(`请求失败：${lastNetworkError?.message || 'unknown'}`);
}

async function loginUser(username, password) {
  const res = await api('POST', '/auth/login', { body: { username, password }, allowError: true });
  if (res && res.__error) {
    if ([400, 401, 403, 404].includes(res.__error.status)) return null;
    throw res.__error;
  }
  if (!res || !res.accessToken || !res.user) return null;
  return res;
}

// ───────────────────────── 内容自检 ─────────────────────────
const TOPIC_NOT_BEFORE = {
  'mc-deep-freeze': '2026-12-08T00:00:00Z',
  'mc-snowball': '2026-12-21T00:00:00Z',
  'mc-dungeons': '2026-12-01T00:00:00Z',
  'mc-sale': '2026-12-17T00:00:00Z',
  'mc-gta6': '2026-12-17T00:00:00Z',
  'vr-peak': '2026-12-27T00:00:00Z',
  'vr-nye': '2026-12-26T00:00:00Z',
  'vr-kaguya': '2026-12-23T00:00:00Z',
  'vr-miku': '2026-12-05T00:00:00Z',
  'vr-update': '2026-11-24T00:00:00Z',
  'vr-ai-label': '2026-10-28T00:00:00Z',
  'con-gta6-time': '2026-12-18T00:00:00Z',
  'con-gta6-sales': '2026-12-17T00:00:00Z',
  'con-gta6-awards': '2026-12-16T00:00:00Z',
  'con-steam-machine': '2026-12-26T00:00:00Z',
  'con-xbox-skydance': '2026-12-18T00:00:00Z',
  'con-ai-dev': '2026-12-18T00:00:00Z',
  'con-danganronpa': '2026-12-26T00:00:00Z',
  'acg-kaguya': '2026-12-23T00:00:00Z',
  'acg-miku': '2026-12-05T00:00:00Z',
  'acg-danganronpa': '2026-12-26T00:00:00Z',
  'acg-bears': '2026-12-29T00:00:00Z',
  'acg-dragon': '2026-12-29T00:00:00Z',
  'acg-hp': '2026-12-29T00:00:00Z',
  'acg-cny': '2026-12-29T00:00:00Z',
  'ph-leica': '2026-12-29T00:00:00Z',
  'ph-lightlog': '2026-12-29T00:00:00Z',
  'ph-lexar': '2026-12-29T00:00:00Z',
  'ph-iphone18e': '2026-12-29T00:00:00Z',
  'fit-trail': '2026-12-29T00:00:00Z',
  'fit-hike': '2026-12-29T00:00:00Z',
  'fit-champions': '2026-12-29T00:00:00Z',
  'fit-pickleball': '2026-12-29T00:00:00Z',
  'fit-heart': '2026-12-29T00:00:00Z',
  'os-deepseek': '2026-12-29T00:00:00Z',
  'os-deepseek-outage': '2026-12-29T00:00:00Z',
  'os-droidmony': '2026-12-29T00:00:00Z',
  'os-pocketnt': '2026-12-29T00:00:00Z',
  'os-deepin': '2026-12-29T00:00:00Z',
  'os-ai-jobs': '2026-12-29T00:00:00Z',
  'os-tabletop': '2026-12-28T00:00:00Z',
  // 调研简报（research-brief.md）使用的最终 topic slug
  'mc-snowball-showdown': '2026-12-21T00:00:00Z',
  'mc-humblers-awaken': '2026-12-01T00:00:00Z',
  'mc-new-year-sale-2026': '2026-12-17T00:00:00Z',
  'mc-gta6-bleed': '2026-12-17T00:00:00Z',
  'mc-winter-spotlight': '2026-12-21T00:00:00Z',
  'vrchat-89979-concurrent': '2026-12-27T00:00:00Z',
  'vrchat-nye-bbno': '2026-12-10T00:00:00Z',
  'vrchat-kaguya-live': '2026-12-23T00:00:00Z',
  'vrchat-miku-yozora': '2026-12-05T00:00:00Z',
  'vrchat-release-2026-4-2': '2026-11-24T00:00:00Z',
  'vrchat-ai-labeling': '2026-10-28T00:00:00Z',
  'gta6-55-percent': '2026-12-18T00:00:00Z',
  'gta6-november-charts': '2026-12-17T00:00:00Z',
  'ny-game-awards-2027': '2026-12-16T00:00:00Z',
  'steam-machine-love': '2026-12-26T00:00:00Z',
  'xbox-skydance-halo-warcraft': '2026-12-18T00:00:00Z',
  'genai-game-dev-debate': '2026-12-18T00:00:00Z',
  'danganronpa-2x2-leak': '2026-12-26T00:00:00Z',
  'ea-savvy-entertainment': '2026-12-16T00:00:00Z',
  'gamemaker-layoffs': '2026-12-17T00:00:00Z',
  'eu-state-aid-games': '2026-12-16T00:00:00Z',
  'boonie-bears-we-2027': '2026-12-29T00:00:00Z',
  'house-of-the-dragon-piracy-2026': '2026-12-29T00:00:00Z',
  'harry-potter-hbo-premiere': '2026-12-29T00:00:00Z',
  'cctv-spring-festival-2027-venues': '2026-12-29T00:00:00Z',
  'xo-kitty-cancelled': '2026-12-29T00:00:00Z',
  'filoni-star-wars-recycling': '2026-12-29T00:00:00Z',
  'acg-kaguya-vrchat': '2026-12-23T00:00:00Z',
  'acg-miku-yozora': '2026-12-05T00:00:00Z',
  'acg-danganronpa-2x2-leak': '2026-12-26T00:00:00Z',
  'leica-q2-monochrom': '2026-12-29T00:00:00Z',
  'lightlog-film-app': '2026-12-20T00:00:00Z',
  'lexar-muse-ssd': '2026-12-29T00:00:00Z',
  'iphone-18e-camera-button-rumor': '2026-12-29T00:00:00Z',
  'pc-hardware-highlights-2026': '2026-12-26T00:00:00Z',
  'chen-lin-100km-dq': '2026-12-29T00:00:00Z',
  'new-year-climb-2027': '2026-12-29T00:00:00Z',
  'china-148-world-titles-2026': '2026-12-29T00:00:00Z',
  'pickleball-finals-guangzhou': '2026-12-29T00:00:00Z',
  'nhs-heart-attack-warning': '2026-12-29T00:00:00Z',
  'droidmony-harmonyos-android': '2026-12-29T00:00:00Z',
  'pocketnt-0-2-9': '2026-12-29T00:00:00Z',
  'deepin-27-agent-os': '2026-12-29T00:00:00Z',
  'deepseek-v41-ascend': '2026-12-29T00:00:00Z',
  'deepseek-outage-dec29': '2026-12-29T00:00:00Z',
  'ai-jobs-entry-level': '2026-12-29T00:00:00Z',
  'anthropic-claude-desktop-test': '2026-12-29T00:00:00Z',
  'moore-threads-ai-compute': '2026-12-29T00:00:00Z',
  'us-data-center-permits-2026': '2026-12-29T00:00:00Z',
  'ai-native-games-36kr': '2026-12-29T00:00:00Z',
};

function validateContent() {
  const errors = [];
  const keys = new Set();
  const titles = new Map();
  const contents = new Map();
  const phase1Titles = new Set(PHASE1_POSTS.map((p) => p.title));
  const phase1Contents = new Set(PHASE1_POSTS.map((p) => p.content));
  const counts = {};
  const authorsByChannel = {};
  const topicAuthors = {};
  const topicCount = {};
  const pinnedByChannel = {};
  const realNamePattern = /MistalCry|wuli123|wuli233|雾黎/;

  for (const p of POSTS) {
    if (!p || typeof p !== 'object') {
      errors.push('存在非对象帖子');
      continue;
    }
    const label = p.key || '(无 key)';
    if (keys.has(p.key)) errors.push(`${label}: key 重复`);
    keys.add(p.key);
    if (titles.has(p.title)) errors.push(`${label}: 标题与 ${titles.get(p.title)} 重复`);
    titles.set(p.title, label);
    if (contents.has(p.content)) errors.push(`${label}: 正文与 ${contents.get(p.content)} 重复`);
    contents.set(p.content, label);
    if (phase1Titles.has(p.title)) errors.push(`${label}: 标题与第一阶段帖子重复`);
    if (phase1Contents.has(p.content)) errors.push(`${label}: 正文与第一阶段帖子重复`);

    const ch = CHANNEL_BY_KEY.get(p.channel);
    if (!ch) {
      errors.push(`${label}: 未知频道 ${p.channel}`);
      continue;
    }
    counts[p.channel] = (counts[p.channel] || 0) + 1;
    (authorsByChannel[p.channel] ||= new Set()).add(p.author);
    if (!ch.members.includes(p.author)) errors.push(`${label}: 作者 ${p.author} 不在频道 ${p.channel}`);
    if (!ch.boards.includes(p.board)) errors.push(`${label}: 板块 ${p.board} 不在频道 ${p.channel}`);
    if (!p.topic || typeof p.topic !== 'string') errors.push(`${label}: 缺少 topic`);
    (topicAuthors[p.topic] ||= new Set()).add(p.author);
    topicCount[p.topic] = (topicCount[p.topic] || 0) + 1;

    const t = Date.parse(p.createdAt);
    if (!(t >= Date.parse('2026-12-16T00:00:00Z') && t <= Date.parse('2026-12-29T10:00:00Z'))) {
      errors.push(`${label}: 时间 ${p.createdAt} 超出 2026-12-16~2026-12-29T10:00Z`);
    }
    const notBefore = TOPIC_NOT_BEFORE[p.topic];
    if (notBefore && t < Date.parse(notBefore)) {
      errors.push(`${label}: 话题 ${p.topic} 早于事实时间 ${notBefore}`);
    }

    const text = String(p.content || '');
    const len = stripWs(text).length;
    const cjk = cjkCount(text);
    const paras = text.split('\n\n').filter((s) => s.trim().length > 0);
    if (len < 150 || len > 380) errors.push(`${label}: 正文长度 ${len} 超出 150–380`);
    if (cjk < 110) errors.push(`${label}: 中文字数 ${cjk} 偏少（<110）`);
    if (paras.length < 2 || paras.length > 4) errors.push(`${label}: 段落数 ${paras.length} 不在 2–4`);
    if (text.includes('@') || text.includes('作为 AI')) errors.push(`${label}: 正文含禁用文本`);
    if (/https?:\/\//i.test(text)) errors.push(`${label}: 正文含 URL（请只写媒体名）`);
    if (realNamePattern.test(`${p.title}\n${text}`)) errors.push(`${label}: 含真实账号名`);

    const title = String(p.title || '');
    if (title.length < 10 || title.length > 50) errors.push(`${label}: 标题长度 ${title.length} 不在 10–50`);
    if (title.includes('@')) errors.push(`${label}: 标题含 @`);

    if (!Number.isInteger(p.likes) || p.likes < 3 || p.likes > 6) {
      errors.push(`${label}: likes ${p.likes} 不在 3–6`);
    }
    if (!Number.isInteger(p.views) || p.views < 80 || p.views > 930) {
      errors.push(`${label}: views ${p.views} 不在 80–930`);
    }
    if (!Number.isInteger(p.shares) || p.shares < 0 || p.shares > 20) {
      errors.push(`${label}: shares ${p.shares} 不在 0–20`);
    }

    // 评论
    const comments = Array.isArray(p.comments) ? p.comments : [];
    let replyCount = 0;
    let nonAuthorCommenter = false;
    for (const c of comments) {
      if (!c || typeof c !== 'object') {
        errors.push(`${label}: 评论不是对象`);
        continue;
      }
      if (!ch.members.includes(c.by)) errors.push(`${label}: 评论者 ${c.by} 不在频道`);
      if (c.by !== p.author) nonAuthorCommenter = true;
      if (!c.text || stripWs(String(c.text)).length < 4) errors.push(`${label}: 评论内容过短`);
      for (const r of c.replies || []) {
        replyCount++;
        if (!ch.members.includes(r.by)) errors.push(`${label}: 回复者 ${r.by} 不在频道`);
        if (!ch.members.includes(r.to || c.by)) errors.push(`${label}: 回复对象 ${r.to} 不在频道`);
        if (r.by !== p.author) nonAuthorCommenter = true;
        if (!r.text || stripWs(String(r.text)).length < 4) errors.push(`${label}: 回复内容过短`);
      }
    }
    const totalComments = comments.length + replyCount;
    if (comments.length < 1) errors.push(`${label}: 至少需要 1 条顶级评论`);
    if (totalComments < 2 || totalComments > 5) errors.push(`${label}: 评论总数 ${totalComments} 不在 2–5`);
    if (!nonAuthorCommenter) errors.push(`${label}: 至少需要 1 位非作者的评论者`);

    if (p.pinned) {
      pinnedByChannel[p.channel] = (pinnedByChannel[p.channel] || 0) + 1;
      if (p.author !== ch.owner) errors.push(`${label}: 置顶帖作者 ${p.author} 不是频道 owner ${ch.owner}`);
    }
  }

  for (const ch of NEW_CHANNELS) {
    const target = CHANNEL_POST_TARGETS[ch.key];
    if (counts[ch.key] !== target) errors.push(`频道 ${ch.key} 帖子数 ${counts[ch.key]} != ${target}`);
    if (pinnedByChannel[ch.key] !== 1) errors.push(`频道 ${ch.key} 置顶帖数量 ${pinnedByChannel[ch.key] || 0} != 1`);
    if ((authorsByChannel[ch.key]?.size || 0) < 4) errors.push(`频道 ${ch.key} 作者少于 4 人`);
  }
  for (const [topic, n] of Object.entries(topicCount)) {
    if (n < 1) errors.push(`话题 ${topic} 帖子数 ${n} < 1`);
    if (n >= 2 && (topicAuthors[topic]?.size || 0) < 2) {
      errors.push(`话题 ${topic} 作者重复（多帖话题需至少 2 位不同作者）`);
    }
  }
  for (const p of POSTS) {
    if (p.pinned && (topicCount[p.topic] || 0) < 2) {
      errors.push(`置顶帖 ${p.key} 所在话题 ${p.topic} 需至少 2 条帖子`);
    }
  }
  for (const k of HOT_KEYWORDS) {
    const hit = POSTS.filter((p) => `${p.title}\n${p.content}`.includes(k.keyword)).length;
    if (!hit) errors.push(`热词「${k.keyword}」未在第二阶段帖子中命中`);
    if (k.searchCount < 20 || k.searchCount > 180) errors.push(`热词「${k.keyword}」search_count 越界`);
    const t = Date.parse(k.lastSearchedAt);
    if (!(t >= Date.parse('2026-12-28T00:00:00Z') && t < Date.parse('2026-12-30T00:00:00Z'))) {
      errors.push(`热词「${k.keyword}」last_searched_at 不在 12-28/29`);
    }
  }
  for (const u of NEW_USERS) {
    const t = Date.parse(u.createdAt);
    if (!(t >= Date.parse('2026-06-01T00:00:00Z') && t < Date.parse('2026-12-01T00:00:00Z'))) {
      errors.push(`用户 ${u.key} 创建时间不在 2026-06~11`);
    }
    if (!u.avatarUrl || !/^https?:\/\//.test(u.avatarUrl)) errors.push(`用户 ${u.key} 缺少网络头像`);
  }
  for (const ch of NEW_CHANNELS) {
    const t = Date.parse(ch.createdAt);
    if (!(t >= Date.parse('2026-12-07T00:00:00Z') && t < Date.parse('2026-12-10T00:00:00Z'))) {
      errors.push(`频道 ${ch.key} 创建时间不在 12-07~12-09`);
    }
    for (const uk of ch.members) {
      if (!USER_BY_KEY.has(uk)) errors.push(`频道 ${ch.key} 成员 ${uk} 未定义`);
      if (uk === ch.owner) continue;
      if (!ch.joinAt?.[uk]) errors.push(`频道 ${ch.key} 缺少 ${uk} 的入频道时间`);
      else if (Date.parse(ch.joinAt[uk]) <= t) errors.push(`频道 ${ch.key} 用户 ${uk} 入频道时间早于频道创建`);
    }
    if (!ch.members.includes(ch.owner)) errors.push(`频道 ${ch.key} 成员列表缺少 owner ${ch.owner}`);
  }
  if (CHANNEL_MEMBER_KEYS) {
    // 仅确保导出的成员矩阵与频道定义一致
    for (const ch of NEW_CHANNELS) {
      if (JSON.stringify(CHANNEL_MEMBER_KEYS[ch.key]) !== JSON.stringify(ch.members)) {
        errors.push(`频道 ${ch.key} 的 CHANNEL_MEMBER_KEYS 不一致`);
      }
    }
  }
  if (errors.length) {
    throw new Error(`内容清单校验失败（${errors.length} 项）：\n - ${errors.join('\n - ')}`);
  }
  const totalComments = POSTS.reduce(
    (sum, p) => sum + p.comments.length + p.comments.reduce((s, c) => s + (c.replies || []).length, 0),
    0,
  );
  const totalReplies = POSTS.reduce(
    (sum, p) => sum + p.comments.reduce((s, c) => s + (c.replies || []).length, 0),
    0,
  );
  log(
    `内容校验通过：${POSTS.length} 帖，频道 ${JSON.stringify(counts)}，评论 ${totalComments}（楼中楼 ${totalReplies}），新热词 ${HOT_KEYWORDS.length}`,
  );
  return { totalComments, totalReplies, counts };
}

// ───────────────────────── 互动时间计划 ─────────────────────────
function buildPlan(startNowMs) {
  const safetyEnd = startNowMs - 120_000; // 所有互动至少早于脚本启动 2 分钟
  const plans = new Map();
  for (const post of POSTS) {
    const ch = CHANNEL_BY_KEY.get(post.channel);
    const rng = mulberry32(hashKey(post.key));
    const postMs = Date.parse(post.createdAt);
    const availMin = (safetyEnd - postMs) / 60_000;
    if (availMin < 6) {
      throw new Error(`帖子 ${post.key}（${post.createdAt}）距当前时间不足 6 分钟，无法安排互动，请检查系统时间`);
    }
    const maxAllowed = availMin - 1.5;
    const baseTop = [6, 17, 31, 48, 66];
    const rawTop = post.comments.map((c, i) => baseTop[i % baseTop.length] + rng() * 3);
    const rawReplies = post.comments.map((c, i) =>
      (c.replies || []).map((r, j) => rawTop[i] + 5 + j * 6 + rng() * 3),
    );
    const rawLikes = [4, 10, 18, 27, 38, 52].slice(0, post.likes).map((v) => v + rng() * 2);
    const maxRaw = Math.max(...rawTop, ...rawReplies.flat(), ...rawLikes);
    const scale = maxRaw > maxAllowed ? (maxAllowed - 2.5) / (maxRaw - 2.5) : 1;
    const adj = (off) => 2.5 + (off - 2.5) * scale;

    const topMsList = rawTop.map((off) => postMs + adj(off) * 60_000);
    const tops = post.comments.map((c, i) => {
      const topMs = topMsList[i];
      const replies = (c.replies || []).map((r, j) => {
        let t = postMs + adj(rawReplies[i][j]) * 60_000;
        if (t < topMs + 60_000) t = topMs + 60_000;
        if (t > safetyEnd) t = safetyEnd;
        return {
          key: `${post.key}#${i}#${j}`,
          parentKey: `${post.key}#${i}`,
          by: r.by,
          text: r.text,
          to: r.to || c.by,
          createdAt: iso(t),
        };
      });
      return {
        key: `${post.key}#${i}`,
        by: c.by,
        text: c.text,
        createdAt: iso(topMs),
        replies,
      };
    });
    const others = ch.members.filter((k) => k !== post.author);
    if (others.length < post.likes) {
      throw new Error(`帖子 ${post.key}: 频道可用点赞成员 ${others.length} 少于 likes ${post.likes}`);
    }
    const start = hashKey(post.key) % others.length;
    const likers = Array.from({ length: post.likes }, (_, k) => others[(start + k) % others.length]);
    const likeTimes = rawLikes.map((off) => iso(Math.min(postMs + adj(off) * 60_000, safetyEnd)));

    const commentLikes = [];
    tops.forEach((top, i) => {
      const cMs = Date.parse(top.createdAt);
      const h = hashKey(top.key);
      const candidates = ch.members.filter((k) => k !== top.by);
      const n = Math.min(h % 4, candidates.length);
      const startIdx = (h >>> 3) % candidates.length;
      for (let k = 0; k < n; k++) {
        const userKey = candidates[(startIdx + k) % candidates.length];
        const t = Math.min(cMs + (4 + k * 5 + rng() * 2) * 60_000, safetyEnd);
        if (t <= cMs + 30_000) continue;
        commentLikes.push({
          key: `${top.key}|${userKey}`,
          commentKey: top.key,
          userKey,
          createdAt: iso(t),
        });
      }
    });

    const allTimes = [
      ...tops.map((t) => Date.parse(t.createdAt)),
      ...tops.flatMap((t) => t.replies.map((r) => Date.parse(r.createdAt))),
      ...likeTimes.map((t) => Date.parse(t)),
    ];
    const lastActivityMs = Math.max(postMs, ...allTimes);
    const pinnedAt = post.pinned
      ? iso(Math.min(postMs + 35 * 60_000, safetyEnd - 5 * 60_000))
      : null;
    plans.set(post.key, { tops, likers, likeTimes, commentLikes, lastActivityMs, safetyEnd, pinnedAt });
  }
  return plans;
}

// ───────────────────────── 清单读写 ─────────────────────────
function loadManifest() {
  if (!fs.existsSync(MANIFEST_PATH)) return null;
  try {
    return JSON.parse(fs.readFileSync(MANIFEST_PATH, 'utf8'));
  } catch (err) {
    throw new Error(`无法解析现有清单 ${MANIFEST_PATH}：${err.message}`);
  }
}
function saveManifest(next) {
  fs.mkdirSync(RUN_DIR, { recursive: true });
  const tmp = `${MANIFEST_PATH}.tmp`;
  fs.writeFileSync(tmp, JSON.stringify(next, null, 2) + '\n', 'utf8');
  fs.renameSync(tmp, MANIFEST_PATH);
}

// ───────────────────────── 数据库快照 ─────────────────────────
function snapshotDb() {
  const tables = [
    'users',
    'channels',
    'boards',
    'channel_members',
    'posts',
    'comments',
    'post_likes',
    'comment_likes',
    'friend_relations',
    'hot_keywords',
    'notifications',
    'channel_audit_logs',
    'daily_channel_stats',
  ];
  const counts = {};
  const q = tables.map((t) => `SELECT '${t}', COUNT(*) FROM \`${t}\``).join(' UNION ALL ');
  for (const [k, v] of rowsOf(q)) counts[k] = Number(v);
  const realRows = rowsOf(
    "SELECT id, username, nickname, status, created_at, updated_at FROM users WHERE username IN ('MistalCry','wuli123') OR nickname='雾黎' ORDER BY id",
  );
  const ids = realRows.map((r) => sqlStr(r[0])).join(',') || "''";
  const realCounts = {};
  const realQueries = {
    posts: `SELECT COUNT(*) FROM posts WHERE author_id IN (${ids})`,
    channels: `SELECT COUNT(*) FROM channels WHERE owner_id IN (${ids})`,
    comments: `SELECT COUNT(*) FROM comments WHERE author_id IN (${ids})`,
    members: `SELECT COUNT(*) FROM channel_members WHERE user_id IN (${ids})`,
    friendRelations: `SELECT COUNT(*) FROM friend_relations WHERE user_id IN (${ids}) OR target_user_id IN (${ids})`,
    notifications: `SELECT COUNT(*) FROM notifications WHERE user_id IN (${ids})`,
  };
  for (const [k, sql] of Object.entries(realQueries)) realCounts[k] = Number(rowsOf(sql)[0]?.[0] || 0);

  const p1ChannelIds = PHASE1_CHANNEL_KEYS.map((k) => sqlStr(phase1.channels[k].id)).join(',') || "''";
  const p1PostIds = PHASE1_POST_IDS.map((id) => sqlStr(id)).join(',') || "''";
  const phase1Channels = rowsOf(
    `SELECT id, name, owner_id, member_count, post_count, status, created_at, updated_at FROM channels WHERE id IN (${p1ChannelIds}) ORDER BY id`,
  );
  const phase1Posts = rowsOf(
    `SELECT id, channel_id, title, created_at, view_count, like_count, comment_count, share_count, is_pinned FROM posts WHERE id IN (${p1PostIds}) ORDER BY id`,
  );
  return {
    at: new Date().toISOString(),
    counts,
    realAccounts: realRows.map((r) => ({
      id: r[0],
      username: r[1],
      nickname: r[2],
      status: r[3],
      createdAt: r[4],
      updatedAt: r[5],
    })),
    realCounts,
    phase1Channels,
    phase1Posts,
  };
}

function compareBaseline(before, after) {
  const issues = [];
  if (JSON.stringify(before.realAccounts) !== JSON.stringify(after.realAccounts)) {
    issues.push('真实账号 users 行发生变化');
  }
  if (JSON.stringify(before.realCounts) !== JSON.stringify(after.realCounts)) {
    issues.push('真实账号关联数据计数发生变化');
  }
  if (JSON.stringify(before.phase1Channels) !== JSON.stringify(after.phase1Channels)) {
    issues.push('第一阶段 5 个频道行发生变化');
  }
  if (JSON.stringify(before.phase1Posts) !== JSON.stringify(after.phase1Posts)) {
    issues.push('第一阶段 42 条帖子行发生变化');
  }
  return issues;
}

// ───────────────────────── 主流程状态 ─────────────────────────
const startNowMs = Date.now();
let state = null;
const tokens = {};
const userIds = {};

const userId = (key) => {
  if (userIds[key]) return userIds[key];
  if (state?.users?.[key]?.id) return state.users[key].id;
  if (PHASE1_USERS[key]?.id) return PHASE1_USERS[key].id;
  throw new Error(`缺少用户 ${key} 的 ID`);
};
const userToken = (key) => {
  if (!tokens[key]) throw new Error(`缺少用户 ${key} 的登录态`);
  return tokens[key];
};
const channelId = (key) => {
  const entry = state.channels?.[key];
  if (!entry?.id) throw new Error(`缺少频道 ${key} 的 ID`);
  return entry.id;
};
const boardId = (channelKey, boardName) => {
  const entry = state.boards?.[`${channelKey}:${boardName}`];
  if (!entry?.id) throw new Error(`缺少板块 ${channelKey}/${boardName} 的 ID`);
  return entry.id;
};
const postId = (key) => {
  const entry = state.posts?.[key];
  if (!entry?.id) throw new Error(`缺少帖子 ${key} 的 ID`);
  return entry.id;
};

async function loginExistingUsers() {
  for (const key of PHASE1_USER_KEYS) {
    const u = PHASE1_USERS[key];
    const login = await loginUser(u.username, PASSWORD);
    if (!login) throw new Error(`第一阶段演示用户 ${u.username} 无法登录，停止以避免误改账号`);
    tokens[key] = login.accessToken;
    userIds[key] = login.user.id;
  }
  log(`已登录 ${PHASE1_USER_KEYS.length} 个第一阶段演示用户`);
}

async function stageUsers() {
  for (const u of NEW_USERS) {
    let login = await loginUser(u.username, PASSWORD);
    if (login) {
      log(`用户 ${u.username} 已存在，复用 id=${login.user.id}`);
    } else {
      const reg = await api('POST', '/auth/register', {
        body: { username: u.username, password: PASSWORD, nickname: u.nickname },
        allowError: true,
      });
      if (reg && reg.__error) {
        throw new Error(
          `注册 ${u.username} 失败：${reg.__error.message}（若用户名已存在但无法登录，请人工检查，脚本不会修改该账号）`,
        );
      }
      login = await loginUser(u.username, PASSWORD);
      if (!login) throw new Error(`注册 ${u.username} 后仍无法登录`);
      log(`注册用户 ${u.username}（${u.nickname}）id=${login.user.id}`);
    }
    tokens[u.key] = login.accessToken;
    userIds[u.key] = login.user.id;
    state.users[u.key] = {
      id: login.user.id,
      username: u.username,
      nickname: u.nickname,
      avatarUrl: u.avatarUrl,
      signature: u.signature,
      region: u.region,
      gender: u.gender,
      createdAt: u.createdAt,
    };
    saveManifest(state);
    await api('PATCH', '/users/me', {
      token: tokens[u.key],
      body: {
        nickname: u.nickname,
        avatarUrl: u.avatarUrl,
        signature: u.signature,
        gender: u.gender,
        region: u.region,
      },
    });
  }
  log(`用户阶段完成：${NEW_USERS.length} 个新用户已登录并校准资料`);
}

async function stageChannels() {
  state.boards ||= {};
  for (const ch of NEW_CHANNELS) {
    const ownerToken = userToken(ch.owner);
    let existingId = state.channels?.[ch.key]?.id;
    if (existingId) {
      const probe = await api('GET', `/channels/${existingId}`, { allowError: true });
      if (probe && probe.__error) existingId = null;
    }
    if (!existingId) {
      const mine = await api('GET', '/channels/mine', { token: ownerToken });
      const items = Array.isArray(mine) ? mine : mine?.items || [];
      const found = items.find((c) => c.name === ch.name && c.ownerId === userId(ch.owner));
      if (found) {
        existingId = found.id;
        log(`频道「${ch.name}」已存在，复用 id=${existingId}`);
      } else {
        const created = await api('POST', '/channels', {
          token: ownerToken,
          body: {
            name: ch.name,
            avatarUrl: ch.avatarUrl,
            coverUrl: ch.coverUrl,
            description: ch.description,
            type: 'PUBLIC',
            visibility: 'PUBLIC_VISIBLE',
          },
        });
        existingId = created.id;
        log(`创建频道「${ch.name}」id=${existingId}（owner=${ch.owner}）`);
      }
    }
    state.channels ||= {};
    state.channels[ch.key] = {
      id: existingId,
      name: ch.name,
      owner: ch.owner,
      description: ch.description,
      avatarUrl: ch.avatarUrl,
      coverUrl: ch.coverUrl,
      createdAt: ch.createdAt,
    };
    saveManifest(state);

    const boardsRes = await api('GET', `/channels/${existingId}/boards`);
    const existingBoards = Array.isArray(boardsRes) ? boardsRes : boardsRes?.items || [];
    for (let index = 0; index < ch.boards.length; index++) {
      const name = ch.boards[index];
      const boardKey = `${ch.key}:${name}`;
      let board = existingBoards.find((b) => b.name === name);
      if (!board) {
        if (name === '综合讨论') {
          throw new Error(`频道「${ch.name}」缺少默认板块「综合讨论」，与预期不符`);
        }
        board = await api('POST', `/channels/${existingId}/boards`, {
          token: ownerToken,
          body: {
            name,
            description: `${ch.name} · ${name}`,
            sort: index,
          },
        });
        log(`  创建板块「${ch.name} / ${name}」id=${board.id}`);
      }
      state.boards[boardKey] = { id: board.id, channelKey: ch.key, name, sort: index };
      saveManifest(state);
    }
  }
  log(`频道阶段完成：${NEW_CHANNELS.length} 个频道、${Object.keys(state.boards).length} 个板块`);
}

async function stageJoins() {
  state.joins ||= {};
  for (const ch of NEW_CHANNELS) {
    const cid = channelId(ch.key);
    for (const uk of ch.members) {
      if (uk === ch.owner) continue;
      const key = `${ch.key}:${uk}`;
      if (state.joins[key]?.ok) continue;
      const res = await api('POST', `/channels/${cid}/join`, {
        token: userToken(uk),
        allowError: true,
      });
      if (res && res.__error) {
        if (String(res.__error.code).includes('ALREADY_JOINED')) {
          state.joins[key] = { ok: true, existed: true };
          log(`  ${uk} 已是「${ch.name}」成员，跳过`);
        } else {
          throw res.__error;
        }
      } else {
        state.joins[key] = { ok: true, existed: false };
      }
      saveManifest(state);
    }
  }
  log(`入频道阶段完成：${Object.keys(state.joins).length} 次加入`);
}

async function stageFriends() {
  state.friends ||= [];
  state.pending ||= [];
  for (const f of FRIENDSHIPS) {
    if (state.friends.some((x) => x.a === f.a && x.b === f.b && x.status === 'ACCEPTED')) continue;
    let requestId = null;
    const sent = await api('POST', '/friends/requests', {
      token: userToken(f.a),
      body: { userId: userId(f.b) },
      allowError: true,
    });
    if (sent && sent.__error) {
      if (String(sent.__error.code).includes('ALREADY_FRIENDS')) {
        state.friends.push({ ...f, status: 'ACCEPTED', requestId: null, existed: true });
        log(`好友 ${f.a} ↔ ${f.b} 已存在，跳过`);
        saveManifest(state);
        continue;
      }
      if (String(sent.__error.code).includes('FRIEND_REQUEST_PENDING')) {
        const incoming = await api('GET', '/friends/requests?direction=incoming&limit=50', {
          token: userToken(f.b),
        });
        const items = Array.isArray(incoming) ? incoming : incoming?.items || [];
        const match = items.find((r) =>
          [r.requesterId, r.userId, r.fromUserId, r.senderId].includes(userId(f.a)),
        );
        if (!match) throw sent.__error;
        requestId = match.id;
      } else {
        throw sent.__error;
      }
    } else {
      requestId = sent.id;
    }
    if (requestId) {
      const accepted = await api('POST', `/friends/requests/${requestId}/accept`, {
        token: userToken(f.b),
        allowError: true,
      });
      if (accepted && accepted.__error && !String(accepted.__error.code).includes('ALREADY')) {
        throw accepted.__error;
      }
    }
    state.friends.push({ ...f, status: 'ACCEPTED', requestId });
    log(`好友 ${f.a} ↔ ${f.b} 已建立（requestId=${requestId}）`);
    saveManifest(state);
  }
  for (const p of PENDING_REQUESTS) {
    if (state.pending.some((x) => x.a === p.a && x.b === p.b)) continue;
    const sent = await api('POST', '/friends/requests', {
      token: userToken(p.a),
      body: { userId: userId(p.b) },
      allowError: true,
    });
    if (sent && sent.__error) {
      if (String(sent.__error.code).includes('FRIEND_REQUEST_PENDING')) {
        state.pending.push({ ...p, status: 'PENDING', requestId: null });
        log(`好友申请 ${p.a} → ${p.b} 已存在（未处理），跳过`);
      } else {
        throw sent.__error;
      }
    } else {
      state.pending.push({ ...p, status: sent?.status || 'PENDING', requestId: sent?.id || null });
      log(`留下未处理好友申请 ${p.a} → ${p.b}（requestId=${sent?.id}）`);
    }
    saveManifest(state);
  }
}

async function stagePosts() {
  state.posts ||= {};
  const ordered = [...POSTS].sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt));
  for (const post of ordered) {
    if (state.posts[post.key]?.id) continue;
    const res = await api('POST', `/channels/${channelId(post.channel)}/posts`, {
      token: userToken(post.author),
      body: {
        boardId: boardId(post.channel, post.board),
        title: post.title,
        content: post.content,
        contentFormat: 'PLAIN',
      },
    });
    state.posts[post.key] = {
      id: res.id,
      channelKey: post.channel,
      boardKey: post.board,
      boardId: boardId(post.channel, post.board),
      authorKey: post.author,
      topic: post.topic,
      title: post.title,
      createdAt: post.createdAt,
      pinned: !!post.pinned,
      views: post.views,
      shares: post.shares,
      plannedLikes: post.likes,
      contentLength: stripWs(post.content).length,
      cjkLength: cjkCount(post.content),
    };
    saveManifest(state);
    log(`帖子 ${post.key} 已创建 id=${res.id}（${post.channel}/${post.author}）`);
  }
  log(`帖子阶段完成：${Object.keys(state.posts).length} 条`);
}

async function stagePins(plans) {
  state.pins ||= {};
  for (const ch of NEW_CHANNELS) {
    const pinnedPost = POSTS.find((p) => p.channel === ch.key && p.pinned);
    if (!pinnedPost) continue;
    if (state.pins[ch.key]?.ok) continue;
    try {
      await api('POST', `/channels/${channelId(ch.key)}/posts/${postId(pinnedPost.key)}/pin`, {
        token: userToken(ch.owner),
      });
      state.pins[ch.key] = {
        ok: true,
        postKey: pinnedPost.key,
        postId: postId(pinnedPost.key),
        at: plans.get(pinnedPost.key).pinnedAt,
      };
      log(`置顶「${ch.name}」→ ${pinnedPost.key} 成功`);
    } catch (err) {
      state.pins[ch.key] = {
        ok: false,
        postKey: pinnedPost.key,
        postId: postId(pinnedPost.key),
        error: err.message,
      };
      log(`置顶「${ch.name}」失败，已记录并跳过：${err.message}`);
    }
    saveManifest(state);
  }
}

async function stageComments(plans) {
  state.comments ||= [];
  const existingKeys = new Set(state.comments.map((c) => c.key));
  const tops = [];
  for (const post of POSTS) {
    const plan = plans.get(post.key);
    for (const top of plan.tops) tops.push({ post, top });
  }
  tops.sort((a, b) => Date.parse(b.top.createdAt) - Date.parse(a.top.createdAt));
  for (const { post, top } of tops) {
    if (existingKeys.has(top.key)) continue;
    const res = await api('POST', `/posts/${postId(post.key)}/comments`, {
      token: userToken(top.by),
      body: { content: top.text },
    });
    state.comments.push({
      key: top.key,
      id: res.id,
      postKey: post.key,
      parentKey: null,
      authorKey: top.by,
      replyToUserKey: null,
      createdAt: top.createdAt,
    });
    existingKeys.add(top.key);
    saveManifest(state);
  }
  log(`顶级评论完成：${state.comments.filter((c) => !c.parentKey).length} 条`);

  const replies = [];
  for (const post of POSTS) {
    const plan = plans.get(post.key);
    for (const top of plan.tops) {
      for (const reply of top.replies) replies.push({ post, reply });
    }
  }
  replies.sort((a, b) => Date.parse(a.reply.createdAt) - Date.parse(b.reply.createdAt));
  for (const { post, reply } of replies) {
    if (existingKeys.has(reply.key)) continue;
    const parent = state.comments.find((c) => c.key === reply.parentKey);
    if (!parent?.id) throw new Error(`回复 ${reply.key} 找不到顶级评论 ${reply.parentKey}`);
    const res = await api('POST', `/posts/${postId(post.key)}/comments`, {
      token: userToken(reply.by),
      body: {
        content: reply.text,
        parentId: parent.id,
        replyToUserId: userId(reply.to),
      },
    });
    state.comments.push({
      key: reply.key,
      id: res.id,
      postKey: post.key,
      parentKey: reply.parentKey,
      authorKey: reply.by,
      replyToUserKey: reply.to,
      createdAt: reply.createdAt,
    });
    existingKeys.add(reply.key);
    saveManifest(state);
  }
  log(`回复完成：${state.comments.filter((c) => c.parentKey).length} 条楼中楼`);
}

async function stagePostLikes(plans) {
  state.likes ||= [];
  const existing = new Set(state.likes.map((l) => l.key));
  for (const post of POSTS) {
    const plan = plans.get(post.key);
    for (let k = 0; k < plan.likers.length; k++) {
      const userKey = plan.likers[k];
      const key = `${post.key}|${userKey}`;
      if (existing.has(key)) continue;
      const res = await api('POST', `/posts/${postId(post.key)}/like`, {
        token: userToken(userKey),
        allowError: true,
      });
      if (res && res.__error) {
        if (String(res.__error.code).includes('ALREADY_LIKED')) {
          log(`  点赞 ${key} 已存在，跳过`);
        } else {
          throw res.__error;
        }
      }
      state.likes.push({
        key,
        postKey: post.key,
        postId: postId(post.key),
        userKey,
        userId: userId(userKey),
        createdAt: plan.likeTimes[k],
      });
      existing.add(key);
      saveManifest(state);
    }
  }
  log(`帖子点赞完成：${state.likes.length} 个`);
}

async function stageCommentLikes(plans) {
  state.commentLikes ||= [];
  const existing = new Set(state.commentLikes.map((l) => l.key));
  const all = [];
  for (const post of POSTS) {
    const plan = plans.get(post.key);
    for (const cl of plan.commentLikes) all.push({ post, cl });
  }
  for (const { post, cl } of all) {
    if (existing.has(cl.key)) continue;
    const comment = state.comments.find((c) => c.key === cl.commentKey);
    if (!comment?.id) throw new Error(`评论点赞找不到评论 ${cl.commentKey}`);
    const res = await api('POST', `/comments/${comment.id}/like`, {
      token: userToken(cl.userKey),
      allowError: true,
    });
    if (res && res.__error && !String(res.__error.code).includes('ALREADY_LIKED')) {
      throw res.__error;
    }
    state.commentLikes.push({
      key: cl.key,
      commentKey: cl.commentKey,
      commentId: comment.id,
      postKey: post.key,
      userKey: cl.userKey,
      userId: userId(cl.userKey),
      createdAt: cl.createdAt,
    });
    existing.add(cl.key);
    saveManifest(state);
  }
  log(`评论点赞完成：${state.commentLikes.length} 个`);
}

function syncDbIds() {
  const chIds = NEW_CHANNELS.map((c) => sqlStr(channelId(c.key))).join(',');
  const uIds = ALL_USER_KEYS.filter((k) => userIds[k]).map((k) => sqlStr(userIds[k])).join(',');
  state.members = rowsOf(
    `SELECT id, channel_id, user_id FROM channel_members WHERE channel_id IN (${chIds}) AND user_id IN (${uIds}) ORDER BY channel_id, joined_at`,
  ).map(([id, cid, uid]) => ({ id, channelId: cid, userId: uid }));

  const idToKey = Object.fromEntries(Object.entries(userIds).map(([k, id]) => [id, k]));
  const newPairSet = new Set(
    [...FRIENDSHIPS, ...PENDING_REQUESTS].map((p) => [p.a, p.b].sort().join('|')),
  );
  const allRels = rowsOf(
    `SELECT id, user_id, target_user_id, status FROM friend_relations WHERE user_id IN (${uIds}) AND target_user_id IN (${uIds}) ORDER BY id`,
  ).map(([id, uid, tid, status]) => ({ id, userId: uid, targetUserId: tid, status }));
  state.friendRelations = allRels.filter((r) => {
    const a = idToKey[r.userId];
    const b = idToKey[r.targetUserId];
    return a && b && newPairSet.has([a, b].sort().join('|'));
  });
  saveManifest(state);
  log(`数据库同步：成员行 ${state.members.length}，新增好友关系行 ${state.friendRelations.length}`);
}

/**
 * ULID 对齐：仅针对第二阶段新增帖子/评论，时间戳部分 = 回填后的 created_at；
 * 同步更新引用列（全部限定在本次新增 ID 上），不做任何删除。
 */
function alignIds() {
  if (state.idAligned) return false;
  const postMap = new Map();
  const commentMap = new Map();
  const usedIds = new Set();
  const makeId = (ms) => {
    let t = ms;
    let id = ulid(t);
    while (usedIds.has(id)) {
      t += 1;
      id = ulid(t);
    }
    usedIds.add(id);
    return id;
  };
  for (const post of [...POSTS].sort((a, b) => Date.parse(a.createdAt) - Date.parse(b.createdAt))) {
    postMap.set(state.posts[post.key].id, makeId(Date.parse(post.createdAt)));
  }
  for (const c of [...state.comments].sort(
    (a, b) => Date.parse(a.createdAt) - Date.parse(b.createdAt) || a.key.localeCompare(b.key),
  )) {
    commentMap.set(c.id, makeId(Date.parse(c.createdAt)));
  }
  const lines = [
    '-- 「群岛 Isles」演示数据第二阶段 ULID 对齐（由 tools/demo/expansion/seed-expansion.mjs 生成）',
    '-- 仅更新第二阶段新增的帖子/评论主键及其引用；时间戳部分 = 回填后的 created_at。',
    'SET NAMES utf8mb4;',
    'SET FOREIGN_KEY_CHECKS=0;',
    'START TRANSACTION;',
  ];
  for (const [oldId, newId] of postMap) {
    lines.push(
      `UPDATE comments SET post_id=${sqlStr(newId)} WHERE post_id=${sqlStr(oldId)};`,
      `UPDATE post_likes SET post_id=${sqlStr(newId)} WHERE post_id=${sqlStr(oldId)};`,
      `UPDATE post_media SET post_id=${sqlStr(newId)} WHERE post_id=${sqlStr(oldId)};`,
      `UPDATE channel_view_logs SET post_id=${sqlStr(newId)} WHERE post_id=${sqlStr(oldId)};`,
      `UPDATE ai_task_logs SET post_id=${sqlStr(newId)} WHERE post_id=${sqlStr(oldId)};`,
      `UPDATE notifications SET post_id=${sqlStr(newId)} WHERE post_id=${sqlStr(oldId)};`,
      `UPDATE notifications SET payload=REPLACE(payload, ${sqlStr(oldId)}, ${sqlStr(newId)}) WHERE payload LIKE ${sqlStr('%' + oldId + '%')};`,
      `UPDATE channel_audit_logs SET target_id=${sqlStr(newId)} WHERE target_id=${sqlStr(oldId)};`,
      `UPDATE channel_audit_logs SET detail=REPLACE(detail, ${sqlStr(oldId)}, ${sqlStr(newId)}) WHERE detail LIKE ${sqlStr('%' + oldId + '%')};`,
      `UPDATE platform_audit_logs SET target_id=${sqlStr(newId)} WHERE target_id=${sqlStr(oldId)};`,
      `UPDATE platform_audit_logs SET detail=REPLACE(detail, ${sqlStr(oldId)}, ${sqlStr(newId)}) WHERE detail LIKE ${sqlStr('%' + oldId + '%')};`,
      `UPDATE reports SET target_id=${sqlStr(newId)} WHERE target_id=${sqlStr(oldId)};`,
      `UPDATE sensitive_word_hits SET target_id=${sqlStr(newId)} WHERE target_id=${sqlStr(oldId)};`,
      `UPDATE posts SET id=${sqlStr(newId)} WHERE id=${sqlStr(oldId)};`,
    );
  }
  for (const [oldId, newId] of commentMap) {
    lines.push(
      `UPDATE comments SET parent_id=${sqlStr(newId)} WHERE parent_id=${sqlStr(oldId)};`,
      `UPDATE comment_likes SET comment_id=${sqlStr(newId)} WHERE comment_id=${sqlStr(oldId)};`,
      `UPDATE notifications SET comment_id=${sqlStr(newId)} WHERE comment_id=${sqlStr(oldId)};`,
      `UPDATE notifications SET payload=REPLACE(payload, ${sqlStr(oldId)}, ${sqlStr(newId)}) WHERE payload LIKE ${sqlStr('%' + oldId + '%')};`,
      `UPDATE ai_task_logs SET comment_id=${sqlStr(newId)} WHERE comment_id=${sqlStr(oldId)};`,
      `UPDATE channel_audit_logs SET target_id=${sqlStr(newId)} WHERE target_id=${sqlStr(oldId)};`,
      `UPDATE channel_audit_logs SET detail=REPLACE(detail, ${sqlStr(oldId)}, ${sqlStr(newId)}) WHERE detail LIKE ${sqlStr('%' + oldId + '%')};`,
      `UPDATE platform_audit_logs SET target_id=${sqlStr(newId)} WHERE target_id=${sqlStr(oldId)};`,
      `UPDATE platform_audit_logs SET detail=REPLACE(detail, ${sqlStr(oldId)}, ${sqlStr(newId)}) WHERE detail LIKE ${sqlStr('%' + oldId + '%')};`,
      `UPDATE reports SET target_id=${sqlStr(newId)} WHERE target_id=${sqlStr(oldId)};`,
      `UPDATE sensitive_word_hits SET target_id=${sqlStr(newId)} WHERE target_id=${sqlStr(oldId)};`,
      `UPDATE comments SET id=${sqlStr(newId)} WHERE id=${sqlStr(oldId)};`,
    );
  }
  lines.push('COMMIT;', 'SET FOREIGN_KEY_CHECKS=1;', '');
  const alignSql = lines.join('\n');
  fs.writeFileSync(ALIGN_SQL_PATH, alignSql, 'utf8');
  runMysql(alignSql);
  for (const post of POSTS) {
    const entry = state.posts[post.key];
    entry.id = postMap.get(entry.id) || entry.id;
  }
  for (const c of state.comments) c.id = commentMap.get(c.id) || c.id;
  for (const l of state.likes) l.postId = postMap.get(l.postId) || l.postId;
  for (const l of state.commentLikes) l.commentId = commentMap.get(l.commentId) || l.commentId;
  for (const pin of Object.values(state.pins || {})) {
    pin.postId = state.posts[pin.postKey]?.id || postMap.get(pin.postId) || pin.postId;
  }
  state.idAligned = {
    at: new Date().toISOString(),
    posts: postMap.size,
    comments: commentMap.size,
    note: '第二阶段帖子/评论 ULID 已对齐回填后的 created_at，引用列同步更新；无删除操作',
  };
  saveManifest(state);
  log(`ULID 对齐完成：帖子 ${postMap.size}、评论 ${commentMap.size}（引用列同步更新，无删除）`);
  return true;
}

function buildBackfillSql(plans) {
  const lines = [
    '-- 「群岛 Isles」演示数据第二阶段回填 SQL（由 tools/demo/expansion/seed-expansion.mjs 生成）',
    '-- 只更新 .run/demo-seed-expansion-manifest.json 中记录的新增 ID；可重复执行（幂等）。',
    'SET NAMES utf8mb4;',
    'START TRANSACTION;',
    '',
    '-- 1. 新用户创建/更新时间（2026-06 至 2026-11）',
  ];
  for (const u of NEW_USERS) {
    const e = state.users[u.key];
    const updated = iso(Date.parse(u.createdAt) + 47 * 60_000);
    lines.push(
      `UPDATE users SET created_at=${sqlStr(sqlDate(u.createdAt))}, updated_at=${sqlStr(sqlDate(updated))} WHERE id=${sqlStr(e.id)} AND username=${sqlStr(u.username)};`,
    );
  }
  lines.push('', '-- 2. 新频道创建时间（2026-12-07 至 2026-12-09）');
  for (const ch of NEW_CHANNELS) {
    const cid = channelId(ch.key);
    lines.push(
      `UPDATE channels SET created_at=${sqlStr(sqlDate(ch.createdAt))}, updated_at=${sqlStr(sqlDate(ch.createdAt))} WHERE id=${sqlStr(cid)} AND owner_id=${sqlStr(userId(ch.owner))};`,
    );
    lines.push('', `-- 频道「${ch.name}」板块`);
    ch.boards.forEach((name, index) => {
      const bid = boardId(ch.key, name);
      const created = iso(Date.parse(ch.createdAt) + index * 3 * 60_000 + (index ? 2 * 60_000 : 0));
      lines.push(
        `UPDATE boards SET created_at=${sqlStr(sqlDate(created))}, updated_at=${sqlStr(sqlDate(created))} WHERE id=${sqlStr(bid)} AND channel_id=${sqlStr(cid)};`,
      );
      lines.push(
        `UPDATE channel_audit_logs SET created_at=${sqlStr(sqlDate(created))} WHERE action='board.create' AND target_id=${sqlStr(bid)};`,
      );
    });
    lines.push(
      `UPDATE channel_audit_logs SET created_at=${sqlStr(sqlDate(ch.createdAt))} WHERE action='channel.create' AND target_id=${sqlStr(cid)};`,
    );
  }
  lines.push('', '-- 3. 入频道时间（早于其在该频道的首帖）');
  for (const m of state.members || []) {
    const ch = NEW_CHANNELS.find((c) => channelId(c.key) === m.channelId);
    const uk = ALL_USER_KEYS.find((k) => userIds[k] === m.userId);
    if (!ch || !uk) continue;
    const joinedAt = uk === ch.owner ? ch.createdAt : ch.joinAt?.[uk];
    if (!joinedAt) throw new Error(`缺少 ${ch.key}/${uk} 的入频道时间`);
    lines.push(
      `UPDATE channel_members SET joined_at=${sqlStr(sqlDate(joinedAt))}, created_at=${sqlStr(sqlDate(joinedAt))}, updated_at=${sqlStr(sqlDate(joinedAt))} WHERE id=${sqlStr(m.id)} AND channel_id=${sqlStr(m.channelId)} AND user_id=${sqlStr(m.userId)};`,
    );
    if (uk !== ch.owner) {
      lines.push(
        `UPDATE channel_audit_logs SET created_at=${sqlStr(sqlDate(joinedAt))} WHERE action='member.join' AND channel_id=${sqlStr(m.channelId)} AND actor_id=${sqlStr(m.userId)};`,
      );
    }
  }
  lines.push('', '-- 4. 帖子时间、浏览量、分享数、置顶时间');
  for (const post of POSTS) {
    const e = state.posts[post.key];
    const plan = plans.get(post.key);
    const updated = iso(plan.lastActivityMs);
    const pinnedSql = post.pinned && plan.pinnedAt
      ? `, pinned_at=${sqlStr(sqlDate(plan.pinnedAt))}`
      : '';
    lines.push(
      `UPDATE posts SET created_at=${sqlStr(sqlDate(post.createdAt))}, updated_at=${sqlStr(sqlDate(updated))}, view_count=${Number(post.views)}, share_count=${Number(post.shares)}${pinnedSql} WHERE id=${sqlStr(e.id)} AND channel_id=${sqlStr(channelId(post.channel))} AND author_id=${sqlStr(userId(post.author))};`,
    );
    lines.push(
      `UPDATE channel_audit_logs SET created_at=${sqlStr(sqlDate(post.createdAt))} WHERE action='post.create' AND target_id=${sqlStr(e.id)};`,
    );
    if (post.pinned && plan.pinnedAt) {
      lines.push(
        `UPDATE channel_audit_logs SET created_at=${sqlStr(sqlDate(plan.pinnedAt))} WHERE action='post.pin' AND target_id=${sqlStr(e.id)};`,
      );
    }
  }
  lines.push('', '-- 5. 评论与回复时间');
  for (const c of state.comments || []) {
    lines.push(
      `UPDATE comments SET created_at=${sqlStr(sqlDate(c.createdAt))} WHERE id=${sqlStr(c.id)} AND post_id=${sqlStr(postId(c.postKey))} AND author_id=${sqlStr(userId(c.authorKey))};`,
    );
    lines.push(
      `UPDATE channel_audit_logs SET created_at=${sqlStr(sqlDate(c.createdAt))} WHERE action='comment.create' AND target_id=${sqlStr(c.id)};`,
    );
    const type = c.parentKey ? 'COMMENT_REPLIED' : 'POST_COMMENTED';
    lines.push(
      `UPDATE notifications SET created_at=${sqlStr(sqlDate(c.createdAt))} WHERE post_id=${sqlStr(postId(c.postKey))} AND comment_id=${sqlStr(c.id)} AND actor_id=${sqlStr(userId(c.authorKey))} AND type='${type}';`,
    );
  }
  lines.push('', '-- 6. 帖子点赞时间');
  for (const l of state.likes || []) {
    lines.push(
      `UPDATE post_likes SET created_at=${sqlStr(sqlDate(l.createdAt))} WHERE post_id=${sqlStr(l.postId)} AND user_id=${sqlStr(l.userId)};`,
    );
    lines.push(
      `UPDATE notifications SET created_at=${sqlStr(sqlDate(l.createdAt))} WHERE post_id=${sqlStr(l.postId)} AND actor_id=${sqlStr(l.userId)} AND type='POST_LIKED';`,
    );
  }
  lines.push('', '-- 7. 评论点赞时间');
  for (const l of state.commentLikes || []) {
    lines.push(
      `UPDATE comment_likes SET created_at=${sqlStr(sqlDate(l.createdAt))} WHERE comment_id=${sqlStr(l.commentId)} AND user_id=${sqlStr(l.userId)};`,
    );
  }
  lines.push('', '-- 8. 新增好友关系时间（按关系行 ID 精确更新）');
  for (const rel of state.friendRelations || []) {
    const a = ALL_USER_KEYS.find((k) => userIds[k] === rel.userId);
    const b = ALL_USER_KEYS.find((k) => userIds[k] === rel.targetUserId);
    const pair =
      (state.friends || []).find((f) => (f.a === a && f.b === b) || (f.a === b && f.b === a)) ||
      (state.pending || []).find((p) => p.a === a && p.b === b);
    if (!pair) continue;
    const createdAt = pair.requestedAt;
    const updatedAt = rel.status === 'ACCEPTED' ? pair.acceptedAt || pair.requestedAt : pair.requestedAt;
    lines.push(
      `UPDATE friend_relations SET created_at=${sqlStr(sqlDate(createdAt))}, updated_at=${sqlStr(sqlDate(updatedAt))} WHERE id=${sqlStr(rel.id)};`,
    );
  }
  lines.push('', '-- 9. 新增热词 upsert（不删除第一阶段已有热词）');
  state.hotKeywords = HOT_KEYWORDS.map((k) => ({
    keyword: k.keyword,
    searchCount: k.searchCount,
    lastSearchedAt: k.lastSearchedAt,
  }));
  for (const k of HOT_KEYWORDS) {
    const createdAt = iso(Date.parse(k.lastSearchedAt) - 26 * 3600_000);
    lines.push(
      `INSERT INTO hot_keywords (id, keyword, search_count, last_searched_at, created_at, updated_at) VALUES (${sqlStr(ulid())}, ${sqlStr(k.keyword)}, ${Number(k.searchCount)}, ${sqlStr(sqlDate(k.lastSearchedAt))}, ${sqlStr(sqlDate(createdAt))}, ${sqlStr(sqlDate(k.lastSearchedAt))}) ON DUPLICATE KEY UPDATE search_count=VALUES(search_count), last_searched_at=VALUES(last_searched_at), updated_at=VALUES(updated_at);`,
    );
  }
  lines.push('', 'COMMIT;', '');
  return lines.join('\n');
}

function runVerification() {
  const postIds = POSTS.map((p) => sqlStr(postId(p.key))).join(',');
  const commentIds = (state.comments || []).map((c) => sqlStr(c.id)).join(',');
  const channelIds = NEW_CHANNELS.map((c) => sqlStr(channelId(c.key))).join(',');
  const newUserIds = NEW_USERS.map((u) => sqlStr(userId(u.key))).join(',');
  const allUserIds = ALL_USER_KEYS.filter((k) => userIds[k]).map((k) => sqlStr(userIds[k])).join(',');
  const boardIds = Object.values(state.boards || {}).map((b) => sqlStr(b.id)).join(',');
  const memberIds = (state.members || []).map((m) => sqlStr(m.id)).join(',') || "''";
  const relationIds = (state.friendRelations || []).map((r) => sqlStr(r.id)).join(',') || "''";
  const keywordList = HOT_KEYWORDS.map((k) => sqlStr(k.keyword)).join(',') || "''";
  const one = (sql) => Number(rowsOf(sql)[0]?.[0] ?? NaN);
  const checks = {};
  checks.users = one(`SELECT COUNT(*) FROM users WHERE id IN (${newUserIds}) AND username IN (${NEW_USERS.map((u) => sqlStr(u.username)).join(',')})`);
  checks.channels = one(`SELECT COUNT(*) FROM channels WHERE id IN (${channelIds}) AND deleted_at IS NULL`);
  checks.boards = one(`SELECT COUNT(*) FROM boards WHERE id IN (${boardIds}) AND deleted_at IS NULL`);
  checks.members = one(`SELECT COUNT(*) FROM channel_members WHERE id IN (${memberIds}) AND status='ACTIVE'`);
  checks.posts = one(`SELECT COUNT(*) FROM posts WHERE id IN (${postIds}) AND status='PUBLISHED' AND deleted_at IS NULL`);
  checks.comments = one(`SELECT COUNT(*) FROM comments WHERE id IN (${commentIds}) AND status='PUBLISHED' AND deleted_at IS NULL`);
  checks.replies = one(`SELECT COUNT(*) FROM comments WHERE id IN (${commentIds}) AND parent_id IS NOT NULL`);
  checks.postLikes = one(`SELECT COUNT(*) FROM post_likes WHERE post_id IN (${postIds}) AND user_id IN (${allUserIds})`);
  checks.commentLikes = one(`SELECT COUNT(*) FROM comment_likes WHERE comment_id IN (${commentIds}) AND user_id IN (${allUserIds})`);
  checks.acceptedFriendRows = one(`SELECT COUNT(*) FROM friend_relations WHERE id IN (${relationIds}) AND status='ACCEPTED'`);
  checks.pendingFriendRows = one(`SELECT COUNT(*) FROM friend_relations WHERE id IN (${relationIds}) AND status='PENDING'`);
  checks.hotKeywords = one(`SELECT COUNT(*) FROM hot_keywords WHERE keyword IN (${keywordList})`);
  checks.pinnedPosts = one(`SELECT COUNT(*) FROM posts WHERE id IN (${postIds}) AND is_pinned=1`);
  checks.timeRange = rowsOf(`SELECT MIN(created_at), MAX(created_at) FROM posts WHERE id IN (${postIds})`)[0] || [];
  checks.postsOutOfWindow = one(`SELECT COUNT(*) FROM posts WHERE id IN (${postIds}) AND (created_at < '2026-12-16 00:00:00' OR created_at > '2026-12-29 10:00:00')`);
  checks.perChannel = rowsOf(`SELECT channel_id, COUNT(*), SUM(is_pinned) FROM posts WHERE id IN (${postIds}) GROUP BY channel_id ORDER BY channel_id`);
  checks.viewsRange = rowsOf(`SELECT MIN(view_count), MAX(view_count), SUM(view_count), SUM(share_count), SUM(like_count), SUM(comment_count) FROM posts WHERE id IN (${postIds})`)[0] || [];
  checks.userTimeOutOfRange = one(`SELECT COUNT(*) FROM users WHERE id IN (${newUserIds}) AND (created_at < '2026-06-01 00:00:00' OR created_at >= '2026-12-01 00:00:00')`);
  checks.channelTimeOutOfRange = one(`SELECT COUNT(*) FROM channels WHERE id IN (${channelIds}) AND (created_at < '2026-12-07 00:00:00' OR created_at >= '2026-12-10 00:00:00')`);
  checks.commentsNotAfterPost = one(`SELECT COUNT(*) FROM comments c JOIN posts p ON p.id=c.post_id WHERE c.id IN (${commentIds}) AND c.created_at <= p.created_at`);
  checks.commentsNotBeforeNow = one(`SELECT COUNT(*) FROM comments WHERE id IN (${commentIds}) AND created_at >= UTC_TIMESTAMP()`);
  checks.likesNotAfterPost = one(`SELECT COUNT(*) FROM post_likes l JOIN posts p ON p.id=l.post_id WHERE l.post_id IN (${postIds}) AND l.user_id IN (${allUserIds}) AND l.created_at <= p.created_at`);
  checks.likesNotBeforeNow = one(`SELECT COUNT(*) FROM post_likes WHERE post_id IN (${postIds}) AND user_id IN (${allUserIds}) AND created_at >= UTC_TIMESTAMP()`);
  checks.commentLikesNotAfterComment = one(`SELECT COUNT(*) FROM comment_likes l JOIN comments c ON c.id=l.comment_id WHERE l.comment_id IN (${commentIds}) AND l.user_id IN (${allUserIds}) AND l.created_at <= c.created_at`);
  checks.commentLikesNotBeforeNow = one(`SELECT COUNT(*) FROM comment_likes WHERE comment_id IN (${commentIds}) AND user_id IN (${allUserIds}) AND created_at >= UTC_TIMESTAMP()`);
  checks.repliesNotAfterParent = one(`SELECT COUNT(*) FROM comments c JOIN comments p ON p.id=c.parent_id WHERE c.id IN (${commentIds}) AND c.parent_id IS NOT NULL AND c.created_at <= p.created_at`);
  checks.replyParentNotTop = one(`SELECT COUNT(*) FROM comments c JOIN comments p ON p.id=c.parent_id WHERE c.id IN (${commentIds}) AND c.parent_id IS NOT NULL AND p.parent_id IS NOT NULL`);
  checks.joinedAfterPost = one(`SELECT COUNT(*) FROM posts p JOIN channel_members m ON m.channel_id=p.channel_id AND m.user_id=p.author_id WHERE p.id IN (${postIds}) AND m.joined_at >= p.created_at`);
  checks.badLikeCounts = one(`SELECT COUNT(*) FROM (SELECT p.id, COUNT(l.user_id) c, SUM(l.user_id=p.author_id) self FROM posts p LEFT JOIN post_likes l ON l.post_id=p.id AND l.user_id IN (${allUserIds}) WHERE p.id IN (${postIds}) GROUP BY p.id HAVING c < 3 OR c > 6 OR self > 0) t`);
  checks.badCommentCounts = one(`SELECT COUNT(*) FROM (SELECT p.id, COUNT(c.id) c FROM posts p LEFT JOIN comments c ON c.post_id=p.id AND c.id IN (${commentIds}) WHERE p.id IN (${postIds}) GROUP BY p.id HAVING c < 2 OR c > 5) t`);
  checks.viewsOutOfRange = one(`SELECT COUNT(*) FROM posts WHERE id IN (${postIds}) AND (view_count < 80 OR view_count > 950)`);
  checks.sharesOutOfRange = one(`SELECT COUNT(*) FROM posts WHERE id IN (${postIds}) AND (share_count < 0 OR share_count > 20)`);
  checks.keywordCountRange = one(`SELECT COUNT(*) FROM hot_keywords WHERE keyword IN (${keywordList}) AND (search_count < 20 OR search_count > 180)`);
  checks.keywordLastSearchedOutOfRange = one(`SELECT COUNT(*) FROM hot_keywords WHERE keyword IN (${keywordList}) AND (last_searched_at < '2026-12-28 00:00:00' OR last_searched_at >= '2026-12-30 00:00:00')`);
  checks.notificationsBeforePost = one(`SELECT COUNT(*) FROM notifications n JOIN posts p ON p.id=n.post_id WHERE n.post_id IN (${postIds}) AND n.created_at < p.created_at`);
  checks.notificationsAfterNow = one(`SELECT COUNT(*) FROM notifications WHERE post_id IN (${postIds}) AND created_at >= UTC_TIMESTAMP()`);
  checks.auditAfterNow = one(`SELECT COUNT(*) FROM channel_audit_logs WHERE channel_id IN (${channelIds}) AND created_at >= UTC_TIMESTAMP()`);
  return checks;
}

async function selfCheck() {
  const login = await loginUser('xiaoman_lin', PASSWORD);
  if (!login) throw new Error('自检：第一阶段演示用户 xiaoman_lin 登录失败');
  const token = login.accessToken;
  const result = { at: new Date().toISOString(), user: 'xiaoman_lin' };

  const feed = await api('GET', '/feed?sort=latest&limit=10', { token });
  const feedItems = feed?.items || [];
  result.feed = {
    count: feedItems.length,
    first: feedItems.slice(0, 5).map((p) => ({ id: p.id, title: p.title, createdAt: p.createdAt, channelName: p.channelName })),
    createdAtDescending: feedItems.every((p, i) => i === 0 || Date.parse(feedItems[i - 1].createdAt) >= Date.parse(p.createdAt)),
  };

  const hot = await api('GET', '/hot?limit=10&range=week');
  const hotItems = hot?.items || [];
  result.hotWeek = {
    count: hotItems.length,
    first: hotItems.slice(0, 5).map((p) => ({
      id: p.id,
      title: p.title,
      createdAt: p.createdAt,
      channelName: p.channelName,
      viewCount: p.viewCount,
      likeCount: p.likeCount,
      commentCount: p.commentCount,
    })),
  };

  const searchMc = await api('GET', `/search?q=${encodeURIComponent('Minecraft')}&type=post&limit=10`, { token });
  const searchMcItems = searchMc?.items || [];
  result.searchMinecraft = {
    count: searchMcItems.length,
    first: searchMcItems.slice(0, 5).map((p) => ({ id: p.id, title: p.title, channelId: p.channelId, channelName: p.channelName })),
  };

  const searchDs = await api('GET', `/search?q=${encodeURIComponent('DeepSeek')}&type=post&limit=10`, { token });
  const searchDsItems = searchDs?.items || [];
  result.searchDeepSeek = {
    count: searchDsItems.length,
    first: searchDsItems.slice(0, 5).map((p) => ({ id: p.id, title: p.title, channelName: p.channelName })),
  };

  const hotKw = await api('GET', '/search/hot?limit=40');
  const hotKwItems = Array.isArray(hotKw) ? hotKw : hotKw?.items || [];
  result.hotKeywords = {
    count: hotKwItems.length,
    missing: HOT_KEYWORDS.map((k) => k.keyword).filter((kw) => !hotKwItems.some((x) => x.keyword === kw)),
    top: hotKwItems.slice(0, 8).map((k) => ({ keyword: k.keyword, searchCount: k.searchCount })),
  };

  const minePinned = POSTS.find((p) => p.channel === 'minecraft' && p.pinned);
  const pinnedMc = await api('GET', `/channels/${channelId('minecraft')}/posts/pinned?limit=20`);
  const pinnedMcItems = pinnedMc?.items || [];
  result.pinnedMinecraft = pinnedMcItems.map((p) => ({ id: p.id, title: p.title, pinned: p.pinned }));

  const detailId = postId(minePinned.key);
  const detail = await api('GET', `/posts/${detailId}`, { token });
  const comments = await api('GET', `/posts/${detailId}/comments?sort=latest&limit=20`, { token });
  const commentItems = comments?.items || [];
  result.minecraftPinnedDetail = {
    id: detail.id,
    title: detail.title,
    authorNickname: detail.authorNickname,
    createdAt: detail.createdAt,
    viewCount: detail.viewCount,
    likeCount: detail.likeCount,
    commentCount: detail.commentCount,
    shareCount: detail.shareCount,
    pinned: detail.pinned,
    topLevelComments: commentItems.length,
    repliesInDetail: commentItems.reduce((s, c) => s + (c.replies?.length || 0), 0),
    sampleComments: commentItems.slice(0, 2).map((c) => ({
      author: c.authorNickname,
      content: c.content,
      createdAt: c.createdAt,
    })),
  };

  const vrDetail = await api('GET', `/channels/${channelId('vrchat')}`);
  result.vrchatChannel = {
    id: vrDetail.id,
    name: vrDetail.name,
    memberCount: vrDetail.memberCount,
    postCount: vrDetail.postCount,
    description: vrDetail.description,
  };

  const blockLogin = await loginUser('block_chen', PASSWORD);
  if (!blockLogin) throw new Error('自检：新用户 block_chen 登录失败');
  const blockToken = blockLogin.accessToken;
  const blockFeed = await api('GET', '/feed?sort=latest&limit=10', { token: blockToken });
  const blockFeedItems = blockFeed?.items || [];
  result.blockChenFeed = {
    count: blockFeedItems.length,
    first: blockFeedItems.slice(0, 3).map((p) => ({ title: p.title, channelName: p.channelName, createdAt: p.createdAt })),
  };
  const mine = await api('GET', '/channels/mine', { token: blockToken });
  const mineItems = Array.isArray(mine) ? mine : mine?.items || [];
  result.blockChenChannels = mineItems.map((c) => ({ id: c.id, name: c.name, postCount: c.postCount, memberCount: c.memberCount }));

  const rec = await api('GET', '/hot/recommendations?limit=10', { token });
  const recItems = Array.isArray(rec) ? rec : rec?.items || [];
  result.recommendations = {
    count: recItems.length,
    first: recItems.slice(0, 8).map((r) => ({
      channelId: r.channelId || r.id,
      name: r.channelName || r.name,
      reason: r.reason,
    })),
  };

  const issues = [];
  if (!feedItems.length) issues.push('feed latest 为空');
  if (!result.feed.createdAtDescending) issues.push('feed latest 时间不是倒序');
  if (!hotItems.length) issues.push('hot week 为空');
  if (!searchMcItems.length) issues.push('搜索 Minecraft 无结果');
  if (!searchMcItems.some((p) => p.channelName === '方块与红石')) issues.push('搜索 Minecraft 结果未包含「方块与红石」频道帖子');
  if (!searchDsItems.length) issues.push('搜索 DeepSeek 无结果');
  if (result.hotKeywords.missing.length) issues.push(`热词接口缺少：${result.hotKeywords.missing.join('、')}`);
  if (!pinnedMcItems.some((p) => p.id === detailId)) issues.push('Minecraft 频道置顶帖未出现在 pinned 列表');
  if (!detail?.id) issues.push('Minecraft 置顶帖详情为空');
  if (!commentItems.length) issues.push('Minecraft 置顶帖评论为空');
  if (vrDetail?.id !== channelId('vrchat')) issues.push('VRChat 频道详情异常');
  if (Number(vrDetail?.postCount) !== 10) issues.push(`VRChat 频道 postCount=${vrDetail?.postCount} != 10`);
  if (Number(vrDetail?.memberCount) !== 9) issues.push(`VRChat 频道 memberCount=${vrDetail?.memberCount} != 9`);
  if (!blockFeedItems.length) issues.push('block_chen 的 feed 为空');
  if (!mineItems.some((c) => c.id === channelId('minecraft'))) issues.push('block_chen 的我的频道缺少 Minecraft 频道');
  if (!recItems.length) issues.push('频道推荐为空');
  result.issues = issues;
  return result;
}

async function main() {
  fs.mkdirSync(RUN_DIR, { recursive: true });
  log(`目标 API：${API_BASE}`);
  log(`数据库：${DB_HOST}:${DB_PORT}/${DB_NAME}（凭据来自 .env.local，不输出密码）`);

  const existing = loadManifest();
  if (existing && existing.complete === true) {
    log('已存在，未重复创建（检测到 .run/demo-seed-expansion-manifest.json 且 complete=true）');
    flushLog();
    return;
  }

  const content = validateContent();
  const plans = buildPlan(startNowMs);

  state = existing || {
    version: 1,
    createdAt: new Date().toISOString(),
    apiBase: API_BASE,
    complete: false,
    users: {},
    channels: {},
    boards: {},
    joins: {},
    pins: {},
    posts: {},
    comments: [],
    likes: [],
    commentLikes: [],
    friends: [],
    pending: [],
    hotKeywords: [],
    counts: {},
  };
  state.apiBase = API_BASE;
  if (!state.baseline) {
    state.baseline = snapshotDb();
    log(
      `基线快照：users=${state.baseline.counts.users} channels=${state.baseline.counts.channels} boards=${state.baseline.counts.boards} posts=${state.baseline.counts.posts} comments=${state.baseline.counts.comments} hot_keywords=${state.baseline.counts.hot_keywords}`,
    );
    saveManifest(state);
  }

  await loginExistingUsers();
  await stageUsers();
  await stageChannels();
  await stageJoins();
  await stageFriends();
  await stagePosts();
  await stagePins(plans);
  await stageComments(plans);
  await stagePostLikes(plans);
  await stageCommentLikes(plans);
  syncDbIds();
  alignIds();

  const sql = buildBackfillSql(plans);
  fs.writeFileSync(BACKFILL_SQL_PATH, sql, 'utf8');
  runMysql(sql);
  log(
    `回填 SQL 已执行（${sql.split('\n').filter((l) => l.startsWith('UPDATE') || l.startsWith('INSERT')).length} 条语句，文件 .run/demo-seed-expansion-backfill.sql）`,
  );

  const verification = runVerification();
  state.verification = verification;
  const failures = [];
  const expectedPerChannel = CHANNEL_POST_TARGETS;
  const sumMembers = NEW_CHANNELS.reduce((s, c) => s + c.members.length, 0);
  const expect = {
    users: NEW_USERS.length,
    channels: NEW_CHANNELS.length,
    boards: NEW_CHANNELS.reduce((s, c) => s + c.boards.length, 0),
    members: sumMembers,
    posts: POSTS.length,
    comments: state.comments.length,
    replies: state.comments.filter((c) => c.parentKey).length,
    postLikes: state.likes.length,
    commentLikes: state.commentLikes.length,
    acceptedFriendRows: FRIENDSHIPS.length * 2,
    pendingFriendRows: PENDING_REQUESTS.length,
    hotKeywords: HOT_KEYWORDS.length,
    pinnedPosts: NEW_CHANNELS.length,
    postsOutOfWindow: 0,
    userTimeOutOfRange: 0,
    channelTimeOutOfRange: 0,
    commentsNotAfterPost: 0,
    commentsNotBeforeNow: 0,
    likesNotAfterPost: 0,
    likesNotBeforeNow: 0,
    commentLikesNotAfterComment: 0,
    commentLikesNotBeforeNow: 0,
    repliesNotAfterParent: 0,
    replyParentNotTop: 0,
    joinedAfterPost: 0,
    badLikeCounts: 0,
    badCommentCounts: 0,
    viewsOutOfRange: 0,
    sharesOutOfRange: 0,
    keywordCountRange: 0,
    keywordLastSearchedOutOfRange: 0,
    notificationsBeforePost: 0,
    notificationsAfterNow: 0,
    auditAfterNow: 0,
  };
  for (const [k, v] of Object.entries(expect)) {
    if (verification[k] !== v) failures.push(`校验 ${k}: 期望 ${v}，实际 ${verification[k]}`);
  }
  const actualPerChannel = {};
  for (const [cid, count, pinned] of verification.perChannel || []) {
    const key = NEW_CHANNELS.find((c) => channelId(c.key) === cid)?.key || cid;
    actualPerChannel[key] = { posts: Number(count), pinned: Number(pinned) };
    if (Number(count) !== expectedPerChannel[key]) failures.push(`频道 ${key} 帖子数 ${count} != ${expectedPerChannel[key]}`);
    if (Number(pinned) !== 1) failures.push(`频道 ${key} 置顶数 ${pinned} != 1`);
  }
  for (const ch of NEW_CHANNELS) {
    if (!actualPerChannel[ch.key]) failures.push(`频道 ${ch.key} 没有帖子`);
  }
  state.after = snapshotDb();
  const baselineIssues = compareBaseline(state.baseline, state.after);
  failures.push(...baselineIssues);

  let selfCheckResult = null;
  try {
    selfCheckResult = await selfCheck();
    state.selfCheck = selfCheckResult;
    for (const issue of selfCheckResult.issues || []) failures.push(`自检：${issue}`);
  } catch (err) {
    failures.push(`自检异常：${err.message}`);
    log(`自检异常：${err.message}`);
  }

  state.counts = {
    users: NEW_USERS.length,
    channels: NEW_CHANNELS.length,
    boards: Object.keys(state.boards).length,
    members: (state.members || []).length,
    posts: POSTS.length,
    comments: state.comments.length,
    replies: state.comments.filter((c) => c.parentKey).length,
    postLikes: state.likes.length,
    commentLikes: state.commentLikes.length,
    acceptedFriendPairs: state.friends.filter((f) => f.status === 'ACCEPTED').length,
    acceptedFriendRows: state.friendRelations.filter((r) => r.status === 'ACCEPTED').length,
    pendingFriendRequests: state.pending.length,
    hotKeywords: HOT_KEYWORDS.length,
    pinnedPosts: Object.values(state.pins).filter((p) => p.ok).length,
  };
  state.failures = failures;
  state.complete = failures.length === 0;
  state.finishedAt = new Date().toISOString();
  saveManifest(state);

  log('──────── 第二阶段扩展结果摘要 ────────');
  log(`新增用户 ${state.counts.users}，频道 ${state.counts.channels}，板块 ${state.counts.boards}，成员 ${state.counts.members}`);
  log(`新增帖子 ${state.counts.posts}，评论 ${state.counts.comments}（其中回复 ${state.counts.replies}），帖子点赞 ${state.counts.postLikes}，评论点赞 ${state.counts.commentLikes}`);
  log(`新增好友 ${state.counts.acceptedFriendPairs} 对（${state.counts.acceptedFriendRows} 行），未处理申请 ${state.counts.pendingFriendRequests}，新热词 ${state.counts.hotKeywords}，置顶 ${state.counts.pinnedPosts}`);
  log(`帖子时间范围：${(verification.timeRange || []).join(' ~ ')}（UTC）`);
  log(`每频道帖子数：${JSON.stringify(actualPerChannel)}`);
  if (selfCheckResult) {
    log(`自检 feed=${selfCheckResult.feed.count}（倒序=${selfCheckResult.feed.createdAtDescending}），hot(week)=${selfCheckResult.hotWeek.count}，search(Minecraft)=${selfCheckResult.searchMinecraft.count}，search(DeepSeek)=${selfCheckResult.searchDeepSeek.count}，热词=${selfCheckResult.hotKeywords.count}，Minecraft置顶评论=${selfCheckResult.minecraftPinnedDetail.topLevelComments}+${selfCheckResult.minecraftPinnedDetail.repliesInDetail}`);
  }
  if (failures.length) {
    log(`存在 ${failures.length} 项问题（complete=false，可修复后重跑续传）：`);
    for (const f of failures) log(`  - ${f}`);
    flushLog();
    process.exitCode = 1;
  } else {
    log('全部校验通过，清单已标记 complete=true。再次运行将直接提示“已存在，未重复创建”。');
    flushLog();
  }
}

main().catch((err) => {
  log(`失败：${err.message}`);
  try {
    if (state) {
      state.failures = state.failures || [];
      if (!state.failures.includes(err.message)) state.failures.push(err.message);
      state.complete = false;
      saveManifest(state);
    }
  } catch {
    /* ignore */
  }
  flushLog();
  process.exit(1);
});
