import DOMPurify from 'dompurify'
import { Marked } from 'marked'

function escapeText(text: string): string {
  return text.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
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
      const url = escapeText(href).replaceAll('"', '&quot;')
      return '<a href="' + url + '" rel="noopener noreferrer">' + label + '</a>'
    },
  },
})

/** 每次用当前完整文本解析，分段到达的标记可以在下一次增量中正常闭合。 */
export function renderAnswer(content: string): string {
  try {
    const html = parser.parse(content, { async: false })
    return DOMPurify.sanitize(html, {
      ALLOWED_TAGS: [
        'p', 'br', 'strong', 'em', 'del', 'blockquote', 'pre', 'code', 'a', 'hr',
        'ol', 'ul', 'li', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
        'table', 'thead', 'tbody', 'tr', 'th', 'td',
      ],
      ALLOWED_ATTR: ['href', 'rel', 'start'],
      ALLOW_DATA_ATTR: false,
      ALLOW_ARIA_ATTR: false,
      ALLOWED_URI_REGEXP: safeHref,
    })
  } catch {
    return escapeText(content)
  }
}
