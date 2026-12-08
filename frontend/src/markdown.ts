/**
 * 轻量 Markdown 渲染器 + 代码高亮（零第三方依赖，离线可用）。
 *
 * 为什么自己写：
 * 1) 教程要求前端离线可构建，额外引入 marked / highlight.js 需要联网安装依赖；
 * 2) 正式正文仍由后端 commonmark + OWASP Sanitizer 渲染（见 QuestionDetailPage 的 bodyHtml），
 *    这里的实现只服务于「编辑器实时预览」和「评论 @提及高亮」；
 * 3) 所有输入先做 HTML 转义，再做受控替换，不拼接任何用户可控的标签/属性，避免 XSS。
 */

const ESCAPE_MAP: Record<string, string> = {
  '&': '&amp;',
  '<': '&lt;',
  '>': '&gt;',
  '"': '&quot;',
  "'": '&#39;',
};

/** HTML 转义：所有进入 DOM 的文本都必须先过这一步。 */
export function escapeHtml(text: string): string {
  return text.replace(/[&<>"']/g, (ch) => ESCAPE_MAP[ch] ?? ch);
}

const JAVA_KEYWORDS = [
  'abstract', 'assert', 'boolean', 'break', 'byte', 'case', 'catch', 'char', 'class', 'const',
  'continue', 'default', 'do', 'double', 'else', 'enum', 'extends', 'final', 'finally', 'float',
  'for', 'if', 'implements', 'import', 'instanceof', 'int', 'interface', 'long', 'native', 'new',
  'package', 'private', 'protected', 'public', 'return', 'short', 'static', 'strictfp', 'super',
  'switch', 'synchronized', 'this', 'throw', 'throws', 'transient', 'try', 'void', 'volatile',
  'while', 'var', 'record', 'sealed', 'permits', 'yield', 'true', 'false', 'null',
];

const JS_KEYWORDS = [
  'async', 'await', 'break', 'case', 'catch', 'class', 'const', 'continue', 'debugger', 'default',
  'delete', 'do', 'else', 'export', 'extends', 'finally', 'for', 'from', 'function', 'if', 'import',
  'in', 'instanceof', 'let', 'new', 'of', 'return', 'static', 'super', 'switch', 'this', 'throw',
  'try', 'typeof', 'var', 'while', 'yield', 'interface', 'type', 'enum', 'implements', 'readonly',
  'true', 'false', 'null', 'undefined',
];

const SQL_KEYWORDS = [
  'select', 'from', 'where', 'and', 'or', 'not', 'null', 'is', 'in', 'like', 'order', 'by', 'group',
  'having', 'limit', 'offset', 'join', 'left', 'right', 'inner', 'outer', 'on', 'as', 'insert',
  'into', 'values', 'update', 'set', 'delete', 'create', 'table', 'index', 'primary', 'key',
  'foreign', 'references', 'varchar', 'int', 'bigint', 'datetime', 'timestamp', 'boolean', 'text',
  'default', 'unique', 'desc', 'asc', 'count', 'sum', 'avg', 'case', 'when', 'then', 'end',
];

const SHELL_KEYWORDS = [
  'cd', 'ls', 'git', 'mvn', 'npm', 'docker', 'curl', 'export', 'echo', 'if', 'then', 'fi', 'for',
  'do', 'done', 'cat', 'grep', 'ssh', 'cp', 'mv', 'rm', 'sudo', 'java', 'node',
];

const KEYWORD_SETS: Record<string, string[]> = {
  java: JAVA_KEYWORDS,
  kotlin: JAVA_KEYWORDS,
  ts: JS_KEYWORDS,
  tsx: JS_KEYWORDS,
  js: JS_KEYWORDS,
  jsx: JS_KEYWORDS,
  javascript: JS_KEYWORDS,
  typescript: JS_KEYWORDS,
  json: ['true', 'false', 'null'],
  sql: SQL_KEYWORDS,
  bash: SHELL_KEYWORDS,
  sh: SHELL_KEYWORDS,
  shell: SHELL_KEYWORDS,
  powershell: SHELL_KEYWORDS,
  yaml: ['true', 'false', 'null', 'on', 'off'],
  yml: ['true', 'false', 'null', 'on', 'off'],
  properties: ['true', 'false'],
};

const HASH_COMMENT_LANGS = new Set(['bash', 'sh', 'shell', 'powershell', 'yaml', 'yml', 'properties', 'dockerfile']);
const DASH_COMMENT_LANGS = new Set(['sql']);

/**
 * 逐 token 扫描而不是逐个 replace，避免字符串里出现关键字时被误着色。
 * 每个 token 单独 escape，因此高亮结果本身也是安全的。
 */
function highlight(code: string, lang: string): string {
  const keywords = new Set(KEYWORD_SETS[lang] ?? []);
  const commentParts = ['\\/\\/[^\\n]*', '\\/\\*[\\s\\S]*?\\*\\/'];
  if (HASH_COMMENT_LANGS.has(lang)) commentParts.push('#[^\\n]*');
  if (DASH_COMMENT_LANGS.has(lang)) commentParts.push('--[^\\n]*');

  const pattern = new RegExp(
    `(${commentParts.join('|')})`                    // 1 注释
    + '|("(?:\\\\.|[^"\\\\])*"|\'(?:\\\\.|[^\'\\\\])*\'|`(?:\\\\.|[^`\\\\])*`)' // 2 字符串
    + '|(\\b\\d+(?:\\.\\d+)?\\b)'                    // 3 数字
    + '|(@[A-Za-z_][\\w.]*)'                         // 4 注解
    + '|([A-Za-z_$][\\w$]*)',                        // 5 标识符
    'g',
  );

  let out = '';
  let last = 0;
  for (let m = pattern.exec(code); m !== null; m = pattern.exec(code)) {
    out += escapeHtml(code.slice(last, m.index));
    // RegExpExecArray 的下标签名是 string，这里显式放宽成 string | undefined 才能安全判空
    const [, comment, str, num, annotation, ident] = m as unknown as (string | undefined)[];
    const token = m[0];
    if (comment) out += `<span class="tok-comment">${escapeHtml(token)}</span>`;
    else if (str) out += `<span class="tok-string">${escapeHtml(token)}</span>`;
    else if (num) out += `<span class="tok-number">${escapeHtml(token)}</span>`;
    else if (annotation) out += `<span class="tok-annotation">${escapeHtml(token)}</span>`;
    else if (ident && keywords.has(ident)) out += `<span class="tok-keyword">${escapeHtml(token)}</span>`;
    else out += escapeHtml(token);
    last = m.index + token.length;
  }
  out += escapeHtml(code.slice(last));
  return out;
}

/** 只允许 http(s)、站内绝对路径和锚点，挡掉 javascript: 之类的伪协议。 */
function safeUrl(url: string): boolean {
  return /^(https?:\/\/|\/|#)/i.test(url);
}

/** 行内语法：代码 > 粗体 > 斜体 > 链接 > @提及。 */
function renderInline(text: string): string {
  let html = escapeHtml(text);

  const codes: string[] = [];
  html = html.replace(/`([^`]+)`/g, (_all, code: string) => {
    codes.push(code);
    return `\u0000${codes.length - 1}\u0000`;
  });

  html = html.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
  html = html.replace(/(^|[^*])\*([^*\n]+)\*/g, '$1<em>$2</em>');

  html = html.replace(/\[([^\]]+)\]\(([^)\s]+)\)/g, (_all, label: string, url: string) => (
    // 非 http(s)/站内路径的链接原样保留文本，不生成 <a>，防止 javascript: 伪协议
    safeUrl(url) ? `<a href="${url}" target="_blank" rel="noreferrer noopener">${label}</a>` : _all
  ));

  html = html.replace(
    /(^|[\s(（>])@([A-Za-z0-9_\u4e00-\u9fa5.-]{2,20})/g,
    '$1<span class="mention">@$2</span>',
  );

  html = html.replace(/\u0000(\d+)\u0000/g, (_all, idx: string) => `<code>${codes[Number(idx)] ?? ''}</code>`);
  return html;
}

/** 块级语法：围栏代码、标题、引用、有序/无序列表、分割线、段落。 */
export function renderMarkdown(source: string): string {
  if (!source || !source.trim()) return '';
  const lines = source.replace(/\r\n?/g, '\n').split('\n');
  const out: string[] = [];
  let listType: 'ul' | 'ol' | null = null;
  let i = 0;

  const closeList = () => {
    if (listType) {
      out.push(`</${listType}>`);
      listType = null;
    }
  };

  while (i < lines.length) {
    const line = lines[i];

    if (/^\s*```/.test(line)) {
      closeList();
      const lang = (/^\s*```(\S*)/.exec(line)?.[1] ?? '').toLowerCase();
      const buffer: string[] = [];
      i += 1;
      while (i < lines.length && !/^\s*```/.test(lines[i])) {
        buffer.push(lines[i]);
        i += 1;
      }
      i += 1; // 跳过结束围栏
      const code = highlight(buffer.join('\n'), lang);
      out.push(`<pre class="code-block"${lang ? ` data-lang="${escapeHtml(lang)}"` : ''}><code>${code}</code></pre>`);
      continue;
    }

    if (!line.trim()) {
      closeList();
      i += 1;
      continue;
    }

    const heading = /^(#{1,4})\s+(.*)$/.exec(line);
    if (heading) {
      closeList();
      const level = heading[1].length;
      out.push(`<h${level} class="md-h">${renderInline(heading[2])}</h${level}>`);
      i += 1;
      continue;
    }

    if (/^\s*(---|\*\*\*)\s*$/.test(line)) {
      closeList();
      out.push('<hr />');
      i += 1;
      continue;
    }

    if (/^\s*>\s?/.test(line)) {
      closeList();
      const quote: string[] = [];
      while (i < lines.length && /^\s*>\s?/.test(lines[i])) {
        quote.push(renderInline(lines[i].replace(/^\s*>\s?/, '')));
        i += 1;
      }
      out.push(`<blockquote>${quote.join('<br />')}</blockquote>`);
      continue;
    }

    const ordered = /^\s*\d+[.)]\s+(.*)$/.exec(line);
    const unordered = /^\s*[-*+]\s+(.*)$/.exec(line);
    if (ordered || unordered) {
      const type: 'ul' | 'ol' = ordered ? 'ol' : 'ul';
      if (listType !== type) {
        closeList();
        listType = type;
        out.push(`<${type}>`);
      }
      out.push(`<li>${renderInline((ordered ?? unordered)?.[1] ?? '')}</li>`);
      i += 1;
      continue;
    }

    closeList();
    const paragraph: string[] = [renderInline(line)];
    i += 1;
    while (i < lines.length && lines[i].trim() && !/^\s*(```|#{1,4}\s|>|[-*+]\s|\d+[.)]\s)/.test(lines[i])) {
      paragraph.push(renderInline(lines[i]));
      i += 1;
    }
    out.push(`<p>${paragraph.join('<br />')}</p>`);
  }

  closeList();
  return out.join('\n');
}

/**
 * 评论只需要纯文本 + @提及高亮（评论不支持 Markdown），
 * 这里单独做一次转义，避免复用 renderMarkdown 时把 * 之类当语法。
 */
export function renderMentionText(source: string): string {
  if (!source) return '';
  return escapeHtml(source)
    .replace(/(^|[\s(（>])@([A-Za-z0-9_\u4e00-\u9fa5.-]{2,20})/g, '$1<span class="mention">@$2</span>')
    .replace(/\n/g, '<br />');
}