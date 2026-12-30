#!/usr/bin/env node
/**
 * 「群岛 Isles」演示数据第二阶段只读自检脚本。
 * 用法：node tools/demo/expansion/verify-expansion.mjs
 * 只读：仅 SELECT 与只读 GET 接口；不执行写 SQL、不调用写接口。
 * 注意：后端 GET /posts/{id} 会记录一次浏览（view_count +1），因此被检查帖子浏览量可能 +1。
 */
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { NEW_CHANNELS, NEW_USERS, HOT_KEYWORDS, FRIENDSHIPS, PENDING_REQUESTS, CHANNEL_POST_TARGETS } from './personas.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '..', '..', '..');
const MANIFEST_PATH = path.join(ROOT, '.run', 'demo-seed-expansion-manifest.json');
const PHASE1_MANIFEST_PATH = path.join(ROOT, '.run', 'demo-seed-manifest.json');
const REPORT_PATH = path.join(ROOT, '.run', 'demo-expansion-verify-report.json');
const API_BASE = (process.env.ISLES_API_BASE || 'http://127.0.0.1:8081/api/v1').replace(/\/+$/, '');
const MYSQL_EXE =
  process.env.ISLES_MYSQL_EXE || 'C:\\Program Files\\MySQL\\MySQL Server 8.0\\bin\\mysql.exe';
const DB_NAME = process.env.ISLES_DB_NAME || 'my_social_channel';
const PASSWORD = process.env.ISLES_DEMO_PASSWORD || 'IslesDemo!2026';

const manifest = JSON.parse(fs.readFileSync(MANIFEST_PATH, 'utf8'));
const phase1 = JSON.parse(fs.readFileSync(PHASE1_MANIFEST_PATH, 'utf8'));
const env = {};
for (const raw of fs.readFileSync(path.join(ROOT, '.env.local'), 'utf8').replace(/^\uFEFF/, '').split(/\r?\n/)) {
  const line = raw.trim();
  if (!line || line.startsWith('#')) continue;
  const i = line.indexOf('=');
  if (i > 0) env[line.slice(0, i).trim()] = line.slice(i + 1).trim().replace(/^['"]|['"]$/g, '');
}
let host = '127.0.0.1';
let port = '3306';
const m = (env.DB_URL || '').match(/^jdbc:mysql:\/\/([^:/?]+)(?::(\d+))?\//);
if (m) {
  host = m[1];
  port = m[2] || '3306';
}
const q = (s) => `'${String(s).replace(/\\/g, '\\\\').replace(/'/g, "''")}'`;
function sql(text) {
  const r = spawnSync(
    MYSQL_EXE,
    ['-h', host, '-P', port, '-u', env.DB_USERNAME || 'isles_app', '--default-character-set=utf8mb4', '-N', '-B', DB_NAME],
    { input: text, env: { ...process.env, MYSQL_PWD: env.DB_PASSWORD }, encoding: 'utf8', maxBuffer: 64 * 1024 * 1024, windowsHide: true },
  );
  if (r.error) throw r.error;
  if (r.status !== 0) throw new Error((r.stderr || '').slice(0, 1000));
  return (r.stdout || '').trim();
}
const rows = (text) => {
  const out = sql(text);
  return out ? out.split(/\r?\n/).map((l) => l.split('\t')) : [];
};
const one = (text) => Number(rows(text)[0]?.[0]);
const check = (name, actual, expected) => ({
  name,
  ok: String(actual) === String(expected),
  actual,
  expected,
});

const results = [];
const postIds = Object.values(manifest.posts).map((p) => q(p.id)).join(',');
const commentIds = manifest.comments.map((c) => q(c.id)).join(',');
const userIds = Object.values(manifest.users).map((u) => q(u.id)).join(',');
const channelIds = Object.values(manifest.channels).map((c) => q(c.id)).join(',');
const boardIds = Object.values(manifest.boards).map((b) => q(b.id)).join(',');
const memberIds = manifest.members.map((x) => q(x.id)).join(',');
const relationIds = manifest.friendRelations.map((x) => q(x.id)).join(',');
const keywords = manifest.hotKeywords.map((k) => q(k.keyword)).join(',') || "''";
const allUserIds = [...Object.values(manifest.users), ...Object.values(phase1.users)]
  .map((u) => q(u.id))
  .join(',');

results.push(check('manifest.complete', manifest.complete, true));
results.push(check('新增用户', one(`SELECT COUNT(*) FROM users WHERE id IN (${userIds}) AND deleted_at IS NULL`), NEW_USERS.length));
results.push(check('新增频道', one(`SELECT COUNT(*) FROM channels WHERE id IN (${channelIds}) AND deleted_at IS NULL`), NEW_CHANNELS.length));
results.push(check('新增板块', one(`SELECT COUNT(*) FROM boards WHERE id IN (${boardIds}) AND deleted_at IS NULL`), NEW_CHANNELS.reduce((s, c) => s + c.boards.length, 0)));
results.push(check('新增成员行', one(`SELECT COUNT(*) FROM channel_members WHERE id IN (${memberIds}) AND status='ACTIVE'`), NEW_CHANNELS.reduce((s, c) => s + c.members.length, 0)));
results.push(check('新增帖子', one(`SELECT COUNT(*) FROM posts WHERE id IN (${postIds}) AND status='PUBLISHED' AND deleted_at IS NULL`), Object.keys(manifest.posts).length));
results.push(check('新增评论', one(`SELECT COUNT(*) FROM comments WHERE id IN (${commentIds}) AND status='PUBLISHED' AND deleted_at IS NULL`), manifest.comments.length));
results.push(check('楼中楼回复', one(`SELECT COUNT(*) FROM comments WHERE id IN (${commentIds}) AND parent_id IS NOT NULL`), manifest.counts.replies));
results.push(check('回复父级为顶级评论', one(`SELECT COUNT(*) FROM comments c JOIN comments p ON p.id=c.parent_id WHERE c.id IN (${commentIds}) AND c.parent_id IS NOT NULL AND p.parent_id IS NOT NULL`), 0));
results.push(check('帖子点赞', one(`SELECT COUNT(*) FROM post_likes WHERE post_id IN (${postIds}) AND user_id IN (${allUserIds})`), manifest.likes.length));
results.push(check('评论点赞', one(`SELECT COUNT(*) FROM comment_likes WHERE comment_id IN (${commentIds}) AND user_id IN (${allUserIds})`), manifest.commentLikes.length));
results.push(check('好友关系 ACCEPTED 行', one(`SELECT COUNT(*) FROM friend_relations WHERE id IN (${relationIds}) AND status='ACCEPTED'`), FRIENDSHIPS.length * 2));
results.push(check('未处理好友申请', one(`SELECT COUNT(*) FROM friend_relations WHERE id IN (${relationIds}) AND status='PENDING'`), PENDING_REQUESTS.length));
results.push(check('新增热词', one(`SELECT COUNT(*) FROM hot_keywords WHERE keyword IN (${keywords})`), HOT_KEYWORDS.length));
results.push(check('置顶帖', one(`SELECT COUNT(*) FROM posts WHERE id IN (${postIds}) AND is_pinned=1`), NEW_CHANNELS.length));
results.push(check('帖子时间在窗口内', one(`SELECT COUNT(*) FROM posts WHERE id IN (${postIds}) AND (created_at < '2026-12-16 00:00:00' OR created_at > '2026-12-29 10:00:00')`), 0));
results.push(check('用户创建时间 2026-06~11', one(`SELECT COUNT(*) FROM users WHERE id IN (${userIds}) AND (created_at < '2026-06-01 00:00:00' OR created_at >= '2026-12-01 00:00:00')`), 0));
results.push(check('频道创建时间 12-07~12-09', one(`SELECT COUNT(*) FROM channels WHERE id IN (${channelIds}) AND (created_at < '2026-12-07 00:00:00' OR created_at >= '2026-12-10 00:00:00')`), 0));
results.push(check('入频道早于其首帖', one(`SELECT COUNT(*) FROM posts p JOIN channel_members m ON m.channel_id=p.channel_id AND m.user_id=p.author_id WHERE p.id IN (${postIds}) AND m.joined_at >= p.created_at`), 0));
results.push(check('评论晚于帖子且早于现在', one(`SELECT COUNT(*) FROM comments c JOIN posts p ON p.id=c.post_id WHERE c.id IN (${commentIds}) AND (c.created_at <= p.created_at OR c.created_at >= UTC_TIMESTAMP())`), 0));
results.push(check('回复晚于父评论', one(`SELECT COUNT(*) FROM comments c JOIN comments p ON p.id=c.parent_id WHERE c.id IN (${commentIds}) AND c.parent_id IS NOT NULL AND c.created_at <= p.created_at`), 0));
results.push(check('点赞晚于帖子且早于现在', one(`SELECT COUNT(*) FROM post_likes l JOIN posts p ON p.id=l.post_id WHERE l.post_id IN (${postIds}) AND l.user_id IN (${allUserIds}) AND (l.created_at <= p.created_at OR l.created_at >= UTC_TIMESTAMP())`), 0));
results.push(check('评论点赞晚于评论', one(`SELECT COUNT(*) FROM comment_likes l JOIN comments c ON c.id=l.comment_id WHERE l.comment_id IN (${commentIds}) AND l.user_id IN (${allUserIds}) AND l.created_at <= c.created_at`), 0));
results.push(check('每帖 3–6 个非作者点赞', one(`SELECT COUNT(*) FROM (SELECT p.id, COUNT(l.user_id) c, SUM(l.user_id=p.author_id) self FROM posts p LEFT JOIN post_likes l ON l.post_id=p.id AND l.user_id IN (${allUserIds}) WHERE p.id IN (${postIds}) GROUP BY p.id HAVING c < 3 OR c > 6 OR self > 0) t`), 0));
results.push(check('每帖 2–5 条评论', one(`SELECT COUNT(*) FROM (SELECT p.id, COUNT(c.id) c FROM posts p LEFT JOIN comments c ON c.post_id=p.id AND c.id IN (${commentIds}) WHERE p.id IN (${postIds}) GROUP BY p.id HAVING c < 2 OR c > 5) t`), 0));
results.push(check('浏览量 80–950', one(`SELECT COUNT(*) FROM posts WHERE id IN (${postIds}) AND (view_count < 80 OR view_count > 950)`), 0));
results.push(check('分享数 0–20', one(`SELECT COUNT(*) FROM posts WHERE id IN (${postIds}) AND (share_count < 0 OR share_count > 20)`), 0));
results.push(check('热词 search_count 20–180', one(`SELECT COUNT(*) FROM hot_keywords WHERE keyword IN (${keywords}) AND (search_count < 20 OR search_count > 180)`), 0));
results.push(check('热词 last_searched_at 在 12-28/29', one(`SELECT COUNT(*) FROM hot_keywords WHERE keyword IN (${keywords}) AND (last_searched_at < '2026-12-28 00:00:00' OR last_searched_at >= '2026-12-30 00:00:00')`), 0));
results.push(check('通知不早于帖子', one(`SELECT COUNT(*) FROM notifications n JOIN posts p ON p.id=n.post_id WHERE n.post_id IN (${postIds}) AND n.created_at < p.created_at`), 0));
results.push(check('通知不晚于现在', one(`SELECT COUNT(*) FROM notifications WHERE post_id IN (${postIds}) AND created_at >= UTC_TIMESTAMP()`), 0));
results.push(check('审计日志不晚于现在', one(`SELECT COUNT(*) FROM channel_audit_logs WHERE channel_id IN (${channelIds}) AND created_at >= UTC_TIMESTAMP()`), 0));
results.push(check('引用完整性：评论→帖子', one(`SELECT COUNT(*) FROM comments c LEFT JOIN posts p ON p.id=c.post_id WHERE c.id IN (${commentIds}) AND p.id IS NULL`), 0));
results.push(check('引用完整性：回复→父评论', one(`SELECT COUNT(*) FROM comments c LEFT JOIN comments p ON p.id=c.parent_id WHERE c.id IN (${commentIds}) AND c.parent_id IS NOT NULL AND p.id IS NULL`), 0));
results.push(check('引用完整性：通知→帖子/评论', one(`SELECT COUNT(*) FROM notifications n WHERE (n.post_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM posts p WHERE p.id=n.post_id)) OR (n.comment_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.id=n.comment_id))`), 0));

const perChannel = rows(
  `SELECT c.name, COUNT(p.id), SUM(p.is_pinned), MIN(p.created_at), MAX(p.created_at) FROM channels c JOIN posts p ON p.channel_id=c.id WHERE c.id IN (${channelIds}) AND p.deleted_at IS NULL GROUP BY c.id ORDER BY c.created_at`,
);
const expectedPerChannel = {
  方块与红石: CHANNEL_POST_TARGETS.minecraft,
  'VRChat 夜航站': CHANNEL_POST_TARGETS.vrchat,
  主机与大作: CHANNEL_POST_TARGETS.console,
  二次元放映厅: CHANNEL_POST_TARGETS.acg,
  取景框: CHANNEL_POST_TARGETS.photo,
  跑过冬天: CHANNEL_POST_TARGETS.fitness,
  开源与效率: CHANNEL_POST_TARGETS.opensource,
};
for (const [name, count, pinned] of perChannel) {
  results.push(check(`频道「${name}」帖子数`, count, expectedPerChannel[name]));
  results.push(check(`频道「${name}」置顶数`, pinned, 1));
}
const timeRange = rows(`SELECT MIN(created_at), MAX(created_at) FROM posts WHERE id IN (${postIds})`)[0];
const realNow = rows(
  "SELECT id, username, nickname, status, created_at, updated_at FROM users WHERE username IN ('MistalCry','wuli123') OR nickname='雾黎' ORDER BY id",
).map((r) => ({ id: r[0], username: r[1], nickname: r[2], status: r[3], createdAt: r[4], updatedAt: r[5] }));
results.push(check('真实账号行未变', JSON.stringify(realNow), JSON.stringify(manifest.baseline.realAccounts)));

// 第一阶段数据未被改动
const p1ChannelIds = Object.values(phase1.channels).map((c) => q(c.id)).join(',');
const p1PostIds = Object.values(phase1.posts).map((p) => q(p.id)).join(',');
const p1ChannelsNow = rows(
  `SELECT id, name, owner_id, member_count, post_count, status, created_at, updated_at FROM channels WHERE id IN (${p1ChannelIds}) ORDER BY id`,
);
const p1PostsNow = rows(
  `SELECT id, channel_id, title, created_at, view_count, like_count, comment_count, share_count, is_pinned FROM posts WHERE id IN (${p1PostIds}) ORDER BY id`,
);
results.push(check('第一阶段频道行未变', JSON.stringify(p1ChannelsNow), JSON.stringify(manifest.baseline.phase1Channels)));
results.push(check('第一阶段帖子行未变', JSON.stringify(p1PostsNow), JSON.stringify(manifest.baseline.phase1Posts)));

// ── API 只读自检 ──
const apiGet = async (pathname, token) => {
  const res = await fetch(API_BASE + pathname, { headers: token ? { Authorization: `Bearer ${token}` } : {} });
  if (!res.ok) throw new Error(`GET ${pathname} -> ${res.status}`);
  return res.json();
};
const loginRes = await fetch(`${API_BASE}/auth/login`, {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ username: 'xiaoman_lin', password: PASSWORD }),
});
if (!loginRes.ok) throw new Error(`演示用户登录失败：HTTP ${loginRes.status}`);
const login = await loginRes.json();
const token = login.accessToken;
const feed = await apiGet('/feed?sort=latest&limit=10', token);
const feedItems = feed.items || [];
const feedDesc = feedItems.every((p, i) => i === 0 || Date.parse(feedItems[i - 1].createdAt) >= Date.parse(p.createdAt));
results.push(check('API /feed?sort=latest 有数据', feedItems.length > 0, true));
results.push(check('API /feed latest 时间倒序', feedDesc, true));
const hot = await apiGet('/hot?limit=10&range=week');
const hotItems = hot.items || [];
results.push(check('API /hot?range=week 有数据', hotItems.length > 0, true));
const searchMc = await apiGet(`/search?q=${encodeURIComponent('Minecraft')}&type=post&limit=10`, token);
const searchMcItems = searchMc.items || [];
results.push(check('API /search?q=Minecraft 有结果', searchMcItems.length > 0, true));
const searchDs = await apiGet(`/search?q=${encodeURIComponent('DeepSeek')}&type=post&limit=10`, token);
const searchDsItems = searchDs.items || [];
results.push(check('API /search?q=DeepSeek 有结果', searchDsItems.length > 0, true));
const hotKeywords = await apiGet('/search/hot?limit=40');
const hotKeywordItems = Array.isArray(hotKeywords) ? hotKeywords : hotKeywords.items || [];
const missingKeywords = HOT_KEYWORDS.map((k) => k.keyword).filter((kw) => !hotKeywordItems.some((x) => x.keyword === kw));
results.push(check('API /search/hot 含全部新增热词', missingKeywords.length, 0));
const detailId = manifest.pins.minecraft?.postId || Object.values(manifest.posts).find((p) => p.pinned)?.id;
const detail = await apiGet(`/posts/${detailId}`, token);
const comments = await apiGet(`/posts/${detailId}/comments?sort=latest&limit=20`, token);
const commentItems = comments.items || [];
const replies = commentItems.flatMap((c) => c.replies || []);
results.push(check('API 帖子详情', detail.id, detailId));
results.push(check('API 评论有楼中楼', replies.length > 0, true));
results.push(check('API 评论 latest 时间倒序', commentItems.every((c, i) => i === 0 || Date.parse(commentItems[i - 1].createdAt) >= Date.parse(c.createdAt)), true));
const pinnedMc = await apiGet(`/channels/${manifest.channels.minecraft.id}/posts/pinned?limit=20`);
results.push(check('API Minecraft 频道置顶帖', (pinnedMc.items || []).some((p) => p.id === detailId), true));
const vrDetail = await apiGet(`/channels/${manifest.channels.vrchat.id}`);
results.push(check('API VRChat 频道详情', vrDetail.id, manifest.channels.vrchat.id));
results.push(check('API VRChat 频道成员数', vrDetail.memberCount, 9));
results.push(check('API VRChat 频道帖子数', vrDetail.postCount, 10));

const failed = results.filter((r) => !r.ok);
const report = {
  at: new Date().toISOString(),
  manifestComplete: manifest.complete,
  counts: manifest.counts,
  timeRangeUtc: timeRange,
  perChannel: perChannel.map(([name, count, pinned, first, last]) => ({ name, posts: Number(count), pinned: Number(pinned), first, last })),
  api: {
    feedLatest: feedItems.slice(0, 5).map((p) => ({ id: p.id, title: p.title, createdAt: p.createdAt, channelName: p.channelName })),
    hotWeek: hotItems.slice(0, 5).map((p) => ({ id: p.id, title: p.title, createdAt: p.createdAt, channelName: p.channelName, viewCount: p.viewCount, likeCount: p.likeCount, commentCount: p.commentCount })),
    searchMinecraft: searchMcItems.slice(0, 5).map((p) => ({ id: p.id, title: p.title, channelName: p.channelName })),
    searchDeepSeek: searchDsItems.slice(0, 5).map((p) => ({ id: p.id, title: p.title, channelName: p.channelName })),
    hotKeywords: hotKeywordItems.slice(0, 12).map((k) => ({ keyword: k.keyword, searchCount: k.searchCount })),
    detail: { id: detail.id, title: detail.title, author: detail.authorNickname, createdAt: detail.createdAt, viewCount: detail.viewCount, likeCount: detail.likeCount, commentCount: detail.commentCount, pinned: detail.pinned },
    commentsLatest: commentItems.map((c) => ({ id: c.id, author: c.authorNickname, content: c.content, createdAt: c.createdAt, likeCount: c.likeCount, replies: (c.replies || []).map((r) => ({ author: r.authorNickname, content: r.content, createdAt: r.createdAt })) })),
  },
  checks: results,
  failed: failed.length,
};
fs.writeFileSync(REPORT_PATH, JSON.stringify(report, null, 2) + '\n', 'utf8');
console.log(`校验项：${results.length}，失败：${failed.length}`);
for (const f of failed) console.log(`  FAIL ${f.name}: actual=${f.actual} expected=${f.expected}`);
console.log(`帖子时间范围（UTC）：${timeRange?.join(' ~ ')}`);
console.log(`每频道：${report.perChannel.map((x) => `${x.name} ${x.posts}帖/置顶${x.pinned}`).join('，')}`);
console.log('feed latest 前 5：');
for (const p of report.api.feedLatest) console.log(`  ${p.createdAt} [${p.channelName}] ${p.title}`);
console.log('hot week 前 5：');
for (const p of report.api.hotWeek) console.log(`  ${p.createdAt} 浏览${p.viewCount}/赞${p.likeCount}/评${p.commentCount} [${p.channelName}] ${p.title}`);
console.log(`search(Minecraft)=${searchMcItems.length}，search(DeepSeek)=${searchDsItems.length}，hotKeywords=${hotKeywordItems.length}`);
console.log(`报告已写入：.run/demo-expansion-verify-report.json`);
if (failed.length) process.exitCode = 1;
