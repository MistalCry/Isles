import { t } from '@/i18n'
import type { Channel, ChannelRoleItem, ChannelSummary } from '@/types/models'
import zhCN from '@/i18n/zh-CN'

// SystemRoles 目前返回固定中文名称，匹配时不能随界面语言改变。
export const SYSTEM_ROLE_NAMES = {
  owner: zhCN.channel.role.owner,
  superAdmin: zhCN.channel.page.superAdmin,
  boardAdmin: zhCN.permission.boardAdmin,
  member: zhCN.permission.member,
}

export function isBoardAdminRole(role?: ChannelRoleItem | null): boolean {
  return Boolean(role?.isSystem && role.name === SYSTEM_ROLE_NAMES.boardAdmin)
}

/**
 * 频道权限点（与后端 ChannelPermissions 保持一致，docs/03 §2.2）。
 * 前端只做展示层隐藏；最终权限以服务端逐资源校验为准（docs/02 §6.3）。
 */
export const CHANNEL_PERMISSIONS = {
  POST_CREATE: 'post.create',
  COMMENT_CREATE: 'comment.create',
  POST_PIN: 'post.pin',
  POST_ESSENCE: 'post.essence',
  POST_DELETE: 'post.delete',
  COMMENT_DELETE: 'comment.delete',
  CHANNEL_SETTINGS: 'channel.settings',
  MEMBER_INVITE: 'channel.member.invite',
  MEMBER_REMOVE: 'channel.member.remove',
  MEMBER_MUTE: 'channel.member.mute',
  MUTE_ALL: 'channel.mute_all',
  ROLE_MANAGE: 'channel.role.manage',
  INVITE_CREATE: 'channel.invite.create',
  INVITE_APPROVE: 'channel.invite.approve',
  VISIBILITY: 'channel.visibility',
  BOARD_MANAGE: 'channel.board.manage',
  CONTENT_MANAGE: 'channel.content.manage',
  LOG_VIEW: 'channel.log.view',
  DATA_VIEW: 'channel.data.view',
  AI_MANAGE: 'channel.ai.manage',
  DISSOLVE: 'channel.dissolve',
} as const

export type ChannelPermission = (typeof CHANNEL_PERMISSIONS)[keyof typeof CHANNEL_PERMISSIONS]

export const ALL_CHANNEL_PERMISSIONS: string[] = Object.values(CHANNEL_PERMISSIONS)

/** 仅频道主拥有的权限（超级管理员也不可解散频道）。 */
export const OWNER_ONLY_PERMISSIONS: string[] = [CHANNEL_PERMISSIONS.DISSOLVE]

export interface PermissionPointMeta {
  code: string
  name: string
  group: string
  description?: string
}

/** 身份组编辑器使用的权限点清单（中文名与后端权限点一一对应）。 */
export const PERMISSION_POINTS: PermissionPointMeta[] = [
  { code: CHANNEL_PERMISSIONS.POST_CREATE, name: t('manage.logs.actionPostCreate'), group: t('permission.content') },
  { code: CHANNEL_PERMISSIONS.COMMENT_CREATE, name: t('permission.comment'), group: t('permission.content') },
  { code: CHANNEL_PERMISSIONS.POST_DELETE, name: t('manage.content.deleteTitle'), group: t('manage.nav.content') },
  { code: CHANNEL_PERMISSIONS.COMMENT_DELETE, name: t('comment.deleteTitle'), group: t('manage.nav.content') },
  { code: CHANNEL_PERMISSIONS.POST_PIN, name: t('permission.pinPost'), group: t('manage.nav.content') },
  { code: CHANNEL_PERMISSIONS.POST_ESSENCE, name: t('permission.featurePost'), group: t('manage.nav.content') },
  { code: CHANNEL_PERMISSIONS.CONTENT_MANAGE, name: t('manage.nav.content'), group: t('manage.nav.content') },
  { code: CHANNEL_PERMISSIONS.BOARD_MANAGE, name: t('manage.nav.boards'), group: t('manage.nav.content') },
  { code: CHANNEL_PERMISSIONS.CHANNEL_SETTINGS, name: t('permission.editProfile'), group: t('common.channel') },
  { code: CHANNEL_PERMISSIONS.VISIBILITY, name: t('permission.editVisibility'), group: t('common.channel') },
  { code: CHANNEL_PERMISSIONS.DISSOLVE, name: t('channel.settings.dissolve'), group: t('common.channel') },
  { code: CHANNEL_PERMISSIONS.MEMBER_INVITE, name: t('permission.inviteMember'), group: t('common.member') },
  { code: CHANNEL_PERMISSIONS.MEMBER_REMOVE, name: t('channel.member.remove'), group: t('common.member') },
  { code: CHANNEL_PERMISSIONS.MEMBER_MUTE, name: t('manage.logs.actionMute'), group: t('common.member') },
  { code: CHANNEL_PERMISSIONS.MUTE_ALL, name: t('channel.settings.tabMuteAll'), group: t('common.member') },
  { code: CHANNEL_PERMISSIONS.INVITE_CREATE, name: t('permission.createInvite'), group: t('common.member') },
  { code: CHANNEL_PERMISSIONS.INVITE_APPROVE, name: t('permission.approveJoin'), group: t('common.member') },
  { code: CHANNEL_PERMISSIONS.ROLE_MANAGE, name: t('permission.manageRole'), group: t('common.member') },
  { code: CHANNEL_PERMISSIONS.LOG_VIEW, name: t('permission.viewLogs'), group: t('permission.operations') },
  { code: CHANNEL_PERMISSIONS.DATA_VIEW, name: t('permission.viewStats'), group: t('permission.operations') },
  { code: CHANNEL_PERMISSIONS.AI_MANAGE, name: t('manage.nav.assistant'), group: t('permission.operations') },
]

export function permissionLabel(code: string): string {
  return PERMISSION_POINTS.find((point) => point.code === code)?.name ?? code
}

/** 频道主判定：ownerId 优先；后端旧响应无 ownerId 时降级用身份组名称。 */
export function isChannelOwner(channel: Channel | null | undefined, userId?: string | null): boolean {
  if (!channel || !userId) return false
  if (channel.ownerId) return channel.ownerId === userId
  return channel.myRoleName === SYSTEM_ROLE_NAMES.owner
}

/** 系统身份组的默认权限兜底（后端未下发 myPermissions 时使用）。 */
function fallbackPermissionsByRole(roleName?: string | null): string[] {
  switch (roleName) {
    case SYSTEM_ROLE_NAMES.owner:
      return [...ALL_CHANNEL_PERMISSIONS]
    case SYSTEM_ROLE_NAMES.superAdmin:
      return ALL_CHANNEL_PERMISSIONS.filter((code) => code !== CHANNEL_PERMISSIONS.DISSOLVE)
    case SYSTEM_ROLE_NAMES.boardAdmin:
      return [
        CHANNEL_PERMISSIONS.POST_CREATE,
        CHANNEL_PERMISSIONS.COMMENT_CREATE,
        CHANNEL_PERMISSIONS.POST_PIN,
        CHANNEL_PERMISSIONS.POST_ESSENCE,
        CHANNEL_PERMISSIONS.POST_DELETE,
        CHANNEL_PERMISSIONS.COMMENT_DELETE,
        CHANNEL_PERMISSIONS.CONTENT_MANAGE,
      ]
    case SYSTEM_ROLE_NAMES.member:
      return [CHANNEL_PERMISSIONS.POST_CREATE, CHANNEL_PERMISSIONS.COMMENT_CREATE]
    default:
      return []
  }
}

/**
 * 解析当前用户在某频道的权限集合：
 * 1) 频道主始终拥有全部权限；
 * 2) 后端返回 myPermissions 时直接使用（支持自定义身份组）；
 * 3) 否则按身份组名称使用系统默认权限兜底。
 */
export function resolveChannelPermissions(
  channel: Channel | null | undefined,
  userId?: string | null,
): Set<string> {
  if (!channel) return new Set()
  if (isChannelOwner(channel, userId)) {
    return new Set(ALL_CHANNEL_PERMISSIONS)
  }
  if (Array.isArray(channel.myPermissions)) {
    return new Set(channel.myPermissions)
  }
  if (!channel.isJoined && !channel.joined) {
    return new Set()
  }
  return new Set(fallbackPermissionsByRole(channel.myRoleName ?? channel.myRole?.name))
}

export function hasChannelPermission(permissions: Set<string>, permission: string): boolean {
  return permissions.has(permission)
}

/** 菜单、概览快捷入口与直接访问使用同一组条件。 */
const sectionPermissions: Record<string, string[]> = {
  home: [CHANNEL_PERMISSIONS.DATA_VIEW],
  data: [CHANNEL_PERMISSIONS.DATA_VIEW],
  profile: [CHANNEL_PERMISSIONS.CHANNEL_SETTINGS],
  apps: [CHANNEL_PERMISSIONS.CHANNEL_SETTINGS],
  activities: [CHANNEL_PERMISSIONS.CHANNEL_SETTINGS],
  content: [CHANNEL_PERMISSIONS.CONTENT_MANAGE],
  reports: [CHANNEL_PERMISSIONS.CONTENT_MANAGE],
  members: [
    CHANNEL_PERMISSIONS.MEMBER_REMOVE,
    CHANNEL_PERMISSIONS.MEMBER_MUTE,
    CHANNEL_PERMISSIONS.ROLE_MANAGE,
    CHANNEL_PERMISSIONS.INVITE_APPROVE,
  ],
  boards: [CHANNEL_PERMISSIONS.BOARD_MANAGE],
  logs: [CHANNEL_PERMISSIONS.LOG_VIEW],
  assistant: [CHANNEL_PERMISSIONS.AI_MANAGE],
}

export function canOpenSection(section: string, permissions: Set<string>): boolean {
  return sectionPermissions[section]?.some(code => permissions.has(code)) ?? false
}

export function firstManageSection(permissions: Set<string>): string | undefined {
  return Object.keys(sectionPermissions).find(section => canOpenSection(section, permissions))
}

export function canManageChannel(permissions: Set<string>): boolean {
  return firstManageSection(permissions) !== undefined
}

/** 频道摘要是否可管理（侧边栏频道选择器用；自定义身份组依赖后端 myPermissions）。 */
export function canManageChannelSummary(channel: ChannelSummary, userId?: string | null): boolean {
  if (isChannelOwner(channel, userId)) return true
  if (Array.isArray(channel.myPermissions)) {
    return canManageChannel(new Set(channel.myPermissions))
  }
  return canManageChannel(new Set(fallbackPermissionsByRole(channel.myRoleName)))
}
