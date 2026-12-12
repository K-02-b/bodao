import { Post, Thread, native } from './model';
import { ask } from './runtime';
function clean(v: unknown, limit = 32000) {
  return String(v || '')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<[^>]{1,512}>/g, '')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&amp;/g, '&')
    .replace(/&nbsp;/g, ' ')
    .trim()
    .slice(0, limit);
}
function timestamp(v: unknown) {
  if (v == null || v === '') return '已导入';
  if (/^\d{10}(\d{3})?$/.test(String(v))) {
    const d = new Date(String(v).length === 10 ? Number(v) * 1000 : Number(v));
    return d.toLocaleString('zh-CN', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    });
  }
  return clean(v, 28);
}
const flag = (v: unknown) => v === true || v === 1 || v === '1' || v === 'true';
export async function fromFile(file: File): Promise<Thread> {
  if (file.size > 64 * 1024 * 1024) throw Error('请选择 64 MiB 以内的单串 JSON');
  let item: any;
  try {
    item = JSON.parse(await file.text());
  } catch {
    throw Error('不是有效的 JSON 归档');
  }
  const val = item?.posts ?? item?.data ?? item;
  if (!val || typeof val !== 'object') throw Error('没有找到楼层');
  const all = Array.isArray(val)
    ? val
    : Object.keys(val)
        .filter((k) => /^\d+$/.test(k) && Array.isArray(val[k]))
        .sort((a, b) => Number(a) - Number(b))
        .flatMap((k) => val[k].map((p: any) => ({ ...p, pageNum: Number(k) })));
  if (!all.length || all.some((obj) => !obj || typeof obj !== 'object' || Array.isArray(obj)))
    throw Error('归档需要包含一条串的楼层数组');
  const thread = item?.thread || {},
    meta = all[0] || {};
  const id = Number(thread.threadId ?? thread.thread_id ?? meta.threadId ?? meta.thread_id ?? meta.id);
  if (!Number.isSafeInteger(id) || id < 1) throw Error('找不到串号');
  const seen = new Set<number>(),
    posts: Post[] = [];
  for (const raw of all) {
    const no = Number(raw?.id ?? raw?.no);
    if (Number(raw.threadId ?? raw.thread_id ?? id) !== id) throw Error('文件包含不同的串，请按单串导入');
    if (!Number.isSafeInteger(no) || no < 1 || no === 9999999 || seen.has(no)) continue;
    seen.add(no);
    const field = String(raw.user_hash || raw.author || raw.cookie || '匿名');
    const author = field.length > 24 || /[;=]|userhash/i.test(field) ? '匿名' : clean(field, 24);
    const body = raw.bodaoText
      ? String(raw.bodaoText).slice(0, 32000)
      : clean(raw.content ?? raw.text ?? raw.body);
    const ref = Number(raw.ref || body.match(/>>\s*(?:No\.)?(\d+)/i)?.[1]);
    const page = Number(raw.pageNum ?? raw.page_num);
    posts.push({
      no,
      n: posts.length + 1,
      author,
      body: body || (raw.img ? '[图片，原文件未附图]' : '[无正文]'),
      time: timestamp(raw.time ?? raw.now ?? raw.timestamp ?? raw.createdAt ?? raw.created_at),
      po: flag(raw.isPo ?? raw.is_po ?? raw.po) || no === id,
      page: Number.isInteger(page) && page >= 0 && page <= 20000 ? Math.max(1, page) : undefined,
      ref: Number.isSafeInteger(ref) && ref > 0 ? ref : undefined,
    });
  }
  if (!posts.length) throw Error('没有找到可读楼层');
  const tags = Array.isArray(thread.tags)
    ? thread.tags
        .map((tag: any) => clean(tag?.tagName || tag?.tag_name || (typeof tag === 'string' ? tag : ''), 30))
        .filter(Boolean)
        .slice(0, 24)
    : [];
  const heading = thread.title || meta.title;
  return {
    key: 'i' + id,
    origin: 'import',
    id,
    posts,
    total: posts.length,
    board: clean(thread.board || '本地导入', 24),
    author: posts[0].author,
    time: posts[0].time,
    photo: undefined,
    title: clean(
      (heading && heading !== '无标题' ? heading : '') || posts[0].body.slice(0, 24) || 'No.' + id,
      64,
    ),
    intro: posts[0].body,
    tags: [...new Set<string>(['导入', ...tags])],
  };
}
export function exportBody(t: Thread, ext: string) {
  const qa = (p: Post) => (p.ref ? '>>No.' + p.ref + '\n' : '');
  if (ext === 'json')
    return JSON.stringify(
      {
        thread: {
          threadId: t.id,
          title: t.title,
          board: t.board,
          cookie: t.author,
          tags: t.tags,
          replies: t.posts.length - 1,
          pageCount: Math.ceil((t.posts.length - 1) / 19),
        },
        posts: t.posts.map((p) => ({
          id: p.no,
          threadId: t.id,
          content: (p.ref && p.body.includes('>>No.' + p.ref) ? '' : qa(p)) + p.body,
          bodaoText: p.body,
          isPo: p.po,
          cookie: p.author,
          time: p.time,
          pageNum: p.n === 1 ? 0 : (p.page ?? Math.ceil((p.n - 1) / 19)),
          ref: p.ref,
        })),
      },
      null,
      2,
    );
  return (
    (ext === 'md' ? '# ' : '') +
    t.title +
    ' · No.' +
    t.id +
    '\n\n' +
    t.posts
      .map(
        (p) =>
          (ext === 'md' ? '## ' : '') +
          p.n +
          ' 楼 · ' +
          p.author +
          (p.po ? ' (PO)' : '') +
          ' · No.' +
          p.no +
          ' · ' +
          p.time +
          '\n\n' +
          qa(p) +
          p.body,
      )
      .join('\n\n')
  );
}
export async function sendFile(t: Thread, ext: string) {
  const name = 'Bodao-' + t.id + '.' + ext;
  const body = exportBody(t, ext);
  if (native) {
    const r = await ask('export', { name, body });
    return r.text || '已保存到文件';
  }
  const url = URL.createObjectURL(
    new Blob([body], { type: ext === 'json' ? 'application/json;charset=utf-8' : 'text/plain;charset=utf-8' }),
  );
  const a = document.createElement('a');
  a.href = url;
  a.download = name;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 45000);
  return '已生成 ' + name;
}
