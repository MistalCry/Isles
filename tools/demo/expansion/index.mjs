/**
 * 第二阶段扩展内容聚合入口。
 * 各内容文件由内容子代理按 CONTENT-SPEC.md 编写，各自导出 POSTS。
 */
import { POSTS as MINECRAFT_VRCHAT } from './content-minecraft-vrchat.mjs';
import { POSTS as CONSOLE_ACG } from './content-console-acg.mjs';
import { POSTS as PHOTO_FITNESS } from './content-photo-fitness.mjs';
import { POSTS as OPENSOURCE } from './content-opensource.mjs';

export const POSTS = [
  ...MINECRAFT_VRCHAT,
  ...CONSOLE_ACG,
  ...PHOTO_FITNESS,
  ...OPENSOURCE,
];
