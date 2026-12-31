import DOMPurify from 'dompurify'
import { Marked } from 'marked'

function escapeText(text: string): string {
  return text.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
}

function escapeAttr(text: string): string {
  return escapeText(text).replaceAll('"', '&quot;')
}

const safeHref = /^(?:https?:\/\/|\/(?![/\\]))/i

// 独立解析器。模型输出的 HTML 只作为文字显示，禁止加载模型指定的远程图片。
const parser = new Marked({
  gfm: true,
  breaks: true,
  renderer: {
    html: ({ text }) => escapeText(text),
    image: ({ text }) => escapeText(text),
    checkbox: ({ checked }) => checked ? '☑ ' : '☐ ',
    link({ href, tokens }) {
      const label = this.parser.parseInline(tokens)
      if (!safeHref.test(href) || /[\s\\]/.test(href)) return label
      const url = escapeAttr(href)
      const external = /^https?:\/\//i.test(href)
      const target = external ? ' target="_blank"' : ''
      return '<a href="' + url + '"' + target + ' rel="noopener noreferrer">' + label + '</a>'
    },
  },
})

/** 内联引用可用的来源（与 AiSource 结构兼容，避免循环依赖只取需要的字段） */
export interface CitationSource {
  title?: string | null
  channelName?: string | null
  url?: string | null
  /** 后端定序编号（帖子 "1"，网页 "W1"）；缺失时按旧规则用数组下标兜底 */
  citation?: string | null
}

export interface CitationLabels {
  /** 无标题/频道/域名时的兜底名，如「来源 1」 */
  sourceFallback: (n: number) => string
  /** 悬停提示：站内去向 */
  internalHint: string
  /** 悬停提示：外部去向 */
  externalHint: string
}

const DEFAULT_LABELS: CitationLabels = {
  sourceFallback: (n) => `Source ${n}`,
  internalHint: 'Island post',
  externalHint: 'External link',
}

const CITATION_TITLE_MAX = 24

function citationLabel(source: CitationSource, n: number, labels: CitationLabels): string {
  const title = source.title?.trim()
  if (title) return title
  const channel = source.channelName?.trim()
  if (channel) return channel
  if (source.url && /^https?:\/\//i.test(source.url)) {
    try {
      const host = new URL(source.url).hostname.replace(/^www\./i, '')
      if (host) return host
    } catch {
      // URL 解析失败走兜底名
    }
  }
  return labels.sourceFallback(n)
}

function truncateLabel(label: string): string {
  const chars = Array.from(label)
  return chars.length > CITATION_TITLE_MAX ? chars.slice(0, CITATION_TITLE_MAX).join('') + '…' : label
}

function citationLink(label: string, sources: CitationSource[], labels: CitationLabels): string | null {
  // 按后端下发的 citation 编号映射，不按数组下标猜；旧数据无编号时数字引用退回下标
  const source =
    sources.find((item) => item.citation?.toUpperCase() === label) ??
    (/^\d+$/.test(label) && sources.every((item) => !item.citation)
      ? sources[Number(label) - 1]
      : undefined)
  if (!source?.url || !safeHref.test(source.url) || /[\s\\]/.test(source.url)) return null
  const external = /^https?:\/\//i.test(source.url)
  const fullLabel = citationLabel(source, Number(label.replace(/^W/i, '')), labels)
  const hint = external ? labels.externalHint : labels.internalHint
  const title = escapeAttr(`${fullLabel} · ${hint}`)
  const target = external ? ' target="_blank"' : ''
  return (
    `<a class="ai-citation" href="${escapeAttr(source.url)}"${target} rel="noopener noreferrer" title="${title}">` +
    `${escapeText(truncateLabel(fullLabel))}<sup class="ai-citation__index">${label}</sup></a>`
  )
}

/**
 * 把正文里的 [n]（帖子）/ [Wn]（网页）内联引用替换为显示来源标题的可点击链接。
 * 只处理净化后 HTML 的文本节点：代码块/行内代码/已有链接内部不替换，
 * [1,2]、arr[1]、[1](url) 这类非引用写法不误转，无对应来源保持原文。
 * 插入的链接全部由本函数构造：href 过白名单、标题与属性全转义。
 */
function linkifyCitations(html: string, sources: CitationSource[], labels: CitationLabels): string {
  if (sources.length === 0) return html
  const parts = html.split(/(<[^>]+>)/g)
  let skipDepth = 0
  return parts
    .map((part) => {
      if (part.startsWith('<')) {
        const match = /^<\s*(\/?)\s*(code|pre|a)\b/i.exec(part)
        if (match) skipDepth = Math.max(0, skipDepth + (match[1] ? -1 : 1))
        return part
      }
      if (skipDepth > 0 || !part.includes('[')) return part
      return part.replace(
        /(^|[^\w![\]])((?:\[W?\d{1,3}\]){1,})(?![(:]|\[)/gi,
        (whole, prefix: string, group: string) => {
          const replaced = group.replace(/\[(W?\d{1,3})\]/gi, (token, label: string) => {
            return citationLink(label.toUpperCase(), sources, labels) ?? token
          })
          return replaced === group ? whole : prefix + replaced
        },
      )
    })
    .join('')
}

/** 每次用当前完整文本解析，分段到达的标记可以在下一次增量中正常闭合。 */
export function renderAnswer(
  content: string,
  sources: CitationSource[] = [],
  labels: CitationLabels = DEFAULT_LABELS,
): string {
  try {
    const html = parser.parse(content, { async: false })
    const clean = DOMPurify.sanitize(html, {
      ALLOWED_TAGS: [
        'p', 'br', 'strong', 'em', 'del', 'blockquote', 'pre', 'code', 'a', 'hr',
        'ol', 'ul', 'li', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
        'table', 'thead', 'tbody', 'tr', 'th', 'td',
      ],
      ALLOWED_ATTR: ['href', 'rel', 'start', 'target'],
      ALLOW_DATA_ATTR: false,
      ALLOW_ARIA_ATTR: false,
      ALLOWED_URI_REGEXP: safeHref,
    })
    return linkifyCitations(clean, sources, labels)
  } catch {
    return escapeText(content)
  }
}

/**
 * 正文实际引用的编号集合（[n] 帖子 / [Wn] 网页，大写归一）。
 * 代码块与行内代码里的方括号不算引用，与 linkifyCitations 的口径一致。
 */
export function citedLabels(content: string): string[] {
  if (!content) return []
  const prose = content.replace(/```[\s\S]*?(?:```|$)/g, ' ').replace(/`[^`\n]*`/g, ' ')
  const labels = new Set<string>()
  for (const match of prose.matchAll(/(?:^|[^\w![\]])((?:\[W?\d{1,3}\])+)(?![(:]|\[)/gi)) {
    for (const token of match[1].matchAll(/\[(W?\d{1,3})\]/gi)) {
      labels.add(token[1].toUpperCase())
    }
  }
  return [...labels]
}
