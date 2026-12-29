import {
  Archive,
  ArchiveX,
  ArrowDown,
  ArrowUp,
  Bell,
  BellPlus,
  Bookmark,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ArchiveRestore as CloudCheck,
  CloudDownload,
  CloudOff,
  Copy,
  Download,
  Ellipsis,
  ExternalLink,
  FileJson,
  FileText,
  Globe2,
  Pause,
  PenLine,
  RefreshCw,
  Reply,
  Search,
  Smile,
  Star,
  Tag,
  UserRound,
  UserRoundX,
  WifiOff,
  X,
} from 'lucide-react';
import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { boards, describe, liveNo, livePage, native, portable, Post, Thread, toggle } from './model';
import { Marks } from './pages';
import {
  ask,
  cancel,
  edit,
  loadPage,
  meta,
  notifyKey,
  offline,
  peek,
  removeLocal,
  saveLocal,
  snapshot,
  subscribeKey,
  useRun,
  view,
} from './runtime';
import { sendFile } from './transfer';
import { Empty, IconButton, Photo, Pick, Row, Switch, SwitchRow, Title, useUI } from './ui';
type UI = ReturnType<typeof useUI>;
export async function copyText(text: string, tip: (s: string) => void) {
  try {
    await navigator.clipboard.writeText(text);
    tip('已复制');
  } catch {
    const a = document.createElement('textarea');
    a.value = text;
    a.style.cssText = 'position:fixed;left:0;bottom:0;opacity:0';
    document.body.appendChild(a);
    a.select();
    const ok = document.execCommand('copy');
    a.remove();
    tip(ok ? '已复制' : '没有剪贴板权限，请手动复制');
  }
}
export function archiveNow(u: UI, k: string, full = false) {
  const t = meta(k);
  if (!t) return;
  if (t.origin === 'live' && !full) {
    u.show('保存到本机', <ChooseArchive k={k} />);
    return;
  }
  u.close();
  void saveLocal(k, full)
    .then(u.tip)
    .catch((e: Error) => u.tip(e.message));
}
function Relink({ source }: { source: Thread }) {
  const u = useUI(),
    [running, wait] = useState(false),
    [error, warn] = useState('');
  async function connect() {
    wait(true);
    warn('');
    try {
      const s = peek().s,
        prev = s.position[source.key],
        liveKey = 'x' + source.id;
      if (!liveNo(liveKey) || source.posts[0].no !== source.id)
        throw Error('这份归档缺少串首或原始串号，请用搜索打开原串。');
      let current = await loadPage(liveKey, 1, false, source.board);
      const a = source.posts[0],
        b = current.posts[0];
      if (a.author !== b.author && a.body.replace(/\s/g, '') !== b.body.replace(/\s/g, ''))
        throw Error('串首内容和发言 ID 都不同，已保留本机原件。');
      const wanted = source.posts.find((p) => p.no === prev?.no);
      const near = wanted?.page || livePage(wanted?.n || 1);
      if (wanted && near > 1 && near <= (current.pages || 1) && !current.loaded?.includes(near)) {
        try {
          current = await loadPage(liveKey, near, false);
        } catch {
          /* A missing page must not prevent opening the thread. */
        }
      }
      const found = current.posts.find((p) => p.no === wanted?.no);
      snapshot(current);
      edit((old) => {
        const extra = old.marks
          .filter(
            (m) =>
              m.key === source.key &&
              current.posts.some((p) => p.no === m.no) &&
              !old.marks.some((p) => p.key === liveKey && p.no === m.no),
          )
          .map((m) => ({ ...m, key: liveKey }));
        return {
          marks: [...extra, ...old.marks],
          tags: {
            ...old.tags,
            [liveKey]: [
              ...new Set([
                ...(old.tags[liveKey] || []),
                ...(old.tags[source.key] || source.tags).filter((x) => x !== '导入'),
              ]),
            ],
          },
        };
      });
      u.open(liveKey, found?.no, found?.n);
      u.tip(wanted && !found ? '已打开原串，未找到原楼层，导入副本已保留' : '已接回原串，导入副本已保留');
    } catch (e) {
      warn((e as Error).message);
    } finally {
      wait(false);
    }
  }
  return (
    <div className="formBody">
      <p>将读取 X 岛 No.{source.id}，核对串首并按原楼号定位。匹配的页面会存为可追更的副本，原归档保持独立。</p>
      <p className="note">只请求串号和页码，本机文件、标签和书签不会上传。</p>
      {error && (
        <p className="note red" role="alert">
          {error}
        </p>
      )}
      <button className="primary wide" onClick={connect} disabled={running}>
        {running ? '正在核对原串…' : '核对并续读'}
      </button>
    </div>
  );
}
function relink(u: UI, t: Thread) {
  u.show('接回 X 岛原串', <Relink source={t} />);
}
export function ChooseArchive({ k }: { k: string }) {
  const u = useUI(),
    { s, busy, online } = useRun(),
    t = meta(k),
    a = s.archive[k];
  if (!t) return null;
  const live = t.origin === 'live';
  const begin = (all: boolean) => {
    u.close();
    void saveLocal(k, all)
      .then(u.tip)
      .catch((e: Error) => u.tip(e.message));
  };
  return (
    <>
      <div className="brief">
        <b>{t.title}</b>
        <small>
          {a
            ? live
              ? '已存 ' + (a.loaded?.length || 0) + ' / ' + (t.pages || 1) + ' 页'
              : '本机已存 ' + a.posts.length + ' 楼'
            : '尚未归档'}{' '}
          · {s.position[k] ? '读到 ' + s.position[k].n + ' 楼' : '未读'}
        </small>
      </div>
      {t.origin === 'import' && !portable && (
        <Row icon={<Globe2 />} label="接回 X 岛原串" disabled={!online} go={() => relink(u, t)} />
      )}
      {busy[k] ? (
        <Row
          label="暂停归档"
          icon={<Pause />}
          hint={busy[k]}
          go={() => {
            cancel(k);
            u.close();
          }}
        />
      ) : (
        <>
          {live && (
            <Row
              icon={<CloudDownload />}
              label={a ? '核对末页' : '仅保存已读页面'}
              hint="保存已加载的文字和楼号"
              disabled={!online}
              go={() => begin(false)}
            />
          )}
          {t.origin !== 'import' && (
            <Row
              icon={<Archive />}
              label={!a ? '整串归档' : live ? '增量更新与补齐缺页' : '补齐最新楼层'}
              hint={
                live ? '逐页保存文字，遇到断网可续存' : Math.max(0, t.total - (a?.total || 0)) + ' 楼待保存'
              }
              disabled={!online}
              go={() => begin(true)}
            />
          )}
        </>
      )}
      {a && (
        <>
          <Row icon={<FileText />} label="导出本机副本" go={() => u.show('导出', <Export k={k} local />)} />
          <Row
            icon={<ArchiveX />}
            label="移除本机副本"
            alert
            go={() =>
              u.show(
                '确认移除',
                <div className="formBody">
                  <p>
                    {t.origin === 'import'
                      ? '移除本机导入的正文。请先导出备份。'
                      : '已订阅的串、书签和进度会保留，离线时无法再读正文。'}
                  </p>
                  <button
                    className="primary danger wide"
                    onClick={() => {
                      removeLocal(k);
                      u.close();
                      u.tip('已移除副本');
                    }}
                  >
                    确认移除
                  </button>
                </div>,
              )
            }
          />
        </>
      )}
      {live && (
        <p className="exp">
          保持应用打开。归档会从上次保存的页继续，已保存的正文可离线阅读。原站需要权限时会暂停。
        </p>
      )}
    </>
  );
}
export function Export({ k, local = false }: { k: string; local?: boolean }) {
  const u = useUI(),
    t = view(k, local),
    [po, just] = useState(false);
  if (!t) return <Empty title="本机尚无正文" />;
  const posts = t.posts.filter((p) => !po || p.po);
  const run = async (ext: string) => {
    try {
      const out = await sendFile({ ...t, tags: peek().s.tags[k] || t.tags, posts }, ext);
      u.close();
      u.tip(out);
    } catch (e) {
      u.tip((e as Error).message);
    }
  };
  return (
    <>
      <p className="note">
        导出当前{local ? '归档' : '已加载'}的 {posts.length} 楼文字。
        {t.origin === 'live' ? '要导出全部文字，请先完成整串归档。' : ''}不含登录信息。
      </p>
      <SwitchRow label="仅导出 PO" checked={po} action={() => just(!po)} />
      <Row label="JSON" hint="保留楼号和引用，可重新导入" icon={<FileJson />} go={() => run('json')} />
      <Row label="Markdown" hint="适合整理和二次编辑" icon={<FileText />} go={() => run('md')} />
      <Row label="纯文本" hint="TXT · UTF-8" icon={<Download />} go={() => run('txt')} />
    </>
  );
}
export function ThreadActions({ k, reader = false }: { k: string; reader?: boolean }) {
  const u = useUI(),
    { s } = useRun(),
    t = meta(k),
    a = s.archive[k],
    f = s.follow.includes(k),
    rem = s.poll.list.includes(k);
  if (!t) return null;
  return (
    <>
      <div className="brief">
        <b>{t.title}</b>
        <small>
          {describe(t)} · No.{t.id}
        </small>
      </div>
      {t.origin === 'import' && !portable && (
        <Row icon={<Globe2 />} label="接回 X 岛原串" disabled={!peek().online} go={() => relink(u, t)} />
      )}
      <Row
        icon={<Star />}
        label={f ? '取消订阅' : '订阅追更'}
        go={() => {
          subscribeKey(k);
          u.close();
          u.tip(f ? '已取消订阅' : '已加入追更');
        }}
      />
      <Row
        icon={<Archive />}
        label={a ? '本机归档与更新' : '保存到本机'}
        go={() => u.show('本机归档', <ChooseArchive k={k} />)}
      />
      <Row
        icon={<BellPlus />}
        label={rem ? '移出单独提醒名单' : '加入单独提醒名单'}
        hint={s.poll.all ? '当前检查全部订阅，独立名单已另存' : '不会改变订阅状态'}
        go={() => {
          notifyKey(k);
          u.close();
          u.tip(rem ? '已移出名单' : '已加入名单');
        }}
      />
      <Row icon={<Bell />} label="消息提醒设置" go={() => u.go({ name: 'reminders' })} />
      {reader && (
        <Row label="查看本串书签" icon={<Bookmark />} go={() => u.show('本串书签', <Marks only={k} />)} />
      )}
      <Row
        icon={<Tag />}
        label="编辑标签"
        hint={(s.tags[k] || t.tags).join(' · ') || '自定义分类'}
        go={() => u.show('编辑标签', <EditTags t={t} />)}
      />
      <Row icon={<FileText />} label="导出文字" go={() => u.show('导出', <Export k={k} />)} />
      <Row
        icon={<Copy />}
        label="复制串号"
        go={() => {
          copyText('No.' + t.id, u.tip);
          u.close();
        }}
      />
      {t.origin === 'live' && (
        <a href={'https://www.nmbxd1.com/t/' + t.id} className="option" target="_blank" rel="noreferrer">
          <ExternalLink />
          在原站打开
        </a>
      )}
      <Row
        icon={<X />}
        label="屏蔽这条串"
        alert
        go={() => {
          edit({ hidden: toggle(s.hidden, k) });
          reader ? u.go({ name: 'home' }) : u.close();
          u.tip('已屏蔽，可在阅读设置解除');
        }}
      />
    </>
  );
}
function EditTags({ t }: { t: Thread }) {
  const u = useUI(),
    { s } = useRun(),
    [txt, put] = useState((s.tags[t.key] || t.tags).join(' '));
  return (
    <div className="formBody">
      <input
        value={txt}
        onChange={(e) => put(e.target.value)}
        placeholder="多个标签用空格分开"
        maxLength={80}
      />
      <button
        className="primary wide"
        onClick={() => {
          edit({ tags: { ...s.tags, [t.key]: [...new Set(txt.split(/[,，\s]+/g).filter(Boolean))] } });
          u.close();
          u.tip('已保存标签');
        }}
      >
        保存标签
      </button>
    </div>
  );
}
function Connection({ k, local, change }: { k: string; local: boolean; change: (x: boolean) => void }) {
  const { online, physical, s, sim } = useRun(),
    u = useUI(),
    a = s.archive[k];
  return (
    <>
      {a?.origin === 'import' ? (
        !portable && <Row icon={<Globe2 />} label="接回 X 岛原串" disabled={!online} go={() => relink(u, a)} />
      ) : (
        <Row
          icon={<Globe2 />}
          label="在线阅读"
          hint="沿用本机进度，查看最新回复"
          disabled={!physical}
          tail={online && !local ? <Check /> : null}
          go={() => {
            offline(false);
            change(false);
            u.close();
          }}
        />
      )}
      <Row
        icon={<Archive />}
        label="读取本机副本"
        hint={a ? '已保存 ' + a.posts.length + ' 楼' : '请先归档'}
        disabled={!a}
        tail={!online || local ? <Check /> : null}
        go={() => {
          change(true);
          u.close();
        }}
      />
      <SwitchRow
        label="模拟断网"
        hint="所有窗口停止联网，保留本机内容"
        checked={sim}
        disabled={!physical}
        action={() => {
          change(false);
          offline(!sim);
          u.close();
        }}
      />
      <Row
        icon={<CloudDownload />}
        label={a ? '管理归档' : '保存到本机'}
        go={() => u.show('本机归档', <ChooseArchive k={k} />)}
      />
    </>
  );
}
function MarkEditor({ t, p }: { t: Thread; p: Post }) {
  const u = useUI(),
    { s } = useRun();
  const val = s.marks.find((m) => m.key === t.key && m.no === p.no);
  const [txt, put] = useState(val?.note || p.body.slice(0, 22));
  const filtered = s.marks.filter((m) => m !== val);
  return (
    <div className="formBody">
      <p className="note">
        {p.n} 楼 · No.{p.no}
      </p>
      <input value={txt} onChange={(e) => put(e.target.value)} placeholder="给这一楼起个名字" maxLength={72} />
      <button
        className="primary wide"
        onClick={() => {
          edit({
            marks: [
              { key: t.key, no: p.no, note: txt.trim() || '第 ' + p.n + ' 楼', time: Date.now() },
              ...filtered,
            ],
          });
          u.close();
          u.tip('书签已保存');
        }}
      >
        保存书签
      </button>
      {val && (
        <button
          className="moreBtn red"
          onClick={() => {
            edit({ marks: filtered });
            u.close();
            u.tip('书签已移除');
          }}
        >
          移除书签
        </button>
      )}
    </div>
  );
}
function Jump({ t, n, go, byPage }: { t: Thread; n: number; go: (n: number) => void; byPage: boolean }) {
  const u = useUI(),
    [unit, pick] = useState(byPage ? '页码' : '楼层'),
    [val, v] = useState('');
  const limit = unit === '楼层' ? t.total : t.origin === 'live' ? t.pages || 1 : Math.ceil(t.total / 15);
  const to = (y: number) => {
    u.close();
    go(y);
  };
  const jump = () => {
    const i = Number(val);
    if (i > 0 && i <= limit && Number.isInteger(i))
      to(unit === '楼层' ? i : i === 1 ? 1 : t.origin === 'live' ? 2 + (i - 1) * 19 : 1 + (i - 1) * 15);
    else u.tip('请输入 1 到 ' + limit + ' 之间的整数');
  };
  return (
    <div className="formBody">
      <Pick
        list={['楼层', '页码']}
        value={unit}
        change={(x) => {
          pick(x);
          v('');
        }}
      />
      <input
        type="number"
        inputMode="numeric"
        value={val}
        onChange={(e) => v(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === 'Enter') jump();
        }}
        placeholder={'输入' + unit + '，1 至 ' + limit}
      />
      <button className="primary wide" onClick={jump}>
        跳转
      </button>
      <div className="row spaced">
        <button className="soft" onClick={() => to(1)}>
          回到首楼
        </button>
        <button className="soft" onClick={() => u.show('本串书签', <Marks only={t.key} />)}>本串书签</button>
        <button className="soft" onClick={() => to(t.total)}>
          最新一楼
        </button>
      </div>
    </div>
  );
}

function Quoted({ post, t, jump }: { post: Post; t: Thread; jump: (n: number) => void }) {
  const u = useUI();
  return (
    <div className="formBody">
      <div className="postMeta">
        <b>{post.author}</b>
        {post.po && <i>PO</i>}
        <small>
          第 {post.n} 楼 · No.{post.no}
        </small>
      </div>
      <p className="quoteBody">{post.body}</p>
      {post.ref && <QuoteLink no={post.ref} t={t} jump={jump} />}
      <button
        className="primary wide"
        onClick={() => {
          u.close();
          jump(post.n);
        }}
      >
        定位到这一楼
      </button>
      <button className="soft wide" onClick={() => t.origin === 'import' ? relink(u, t) : u.go({ name: 'compose', key: t.key, ref: post.no })}>
        {t.origin === 'import' ? '接回原串' : '引用回复'}
      </button>
    </div>
  );
}
function QuoteLink({ no, t, jump }: { no: number; t: Thread; jump: (n: number) => void }) {
  const u = useUI(),
    p = t.posts.find((z) => z.no === no),
    { s } = useRun();
  const usable = p && !s.muted.includes(p.author);
  return (
    <button
      className="quoteLink"
      onClick={() => {
        if (usable) {
          u.show('引用预览', <Quoted post={p} t={t} jump={jump} />);
          return;
        }
        u.show(
          '引用预览',
          <div className="formBody">
            <p className="note">{p ? '已屏蔽这枚饼干' : '本机还没有保存这一楼。'}</p>
            {t.origin === 'live' && (
              <a
                className="soft wide"
                target="_blank"
                rel="noreferrer"
                href={'https://www.nmbxd1.com/Home/Forum/ref?id=' + no}
              >
                在原站查看
              </a>
            )}
          </div>,
        );
      }}
    >
      <span>» No.{no} {usable ? ` · 查看 ${p.n} 楼 ›` : ''}</span>
      <b>{usable ? p.body : '查看引用'}</b>
    </button>
  );
}
type Spot = NonNullable<UI['route']['reader']>;
const readingPlaces = new WeakMap<UI['route'], Spot>();
export function Reader() {
  const u = useUI(),
    { s, online, busy } = useRun();
  const resume = useRef(readingPlaces.get(u.route)).current;
  const k = u.route.key!,
    live = liveNo(k) > 0,
    [local, setLocal] = useState(resume?.local ?? u.route.local ?? false);
  const t = view(k, local);
  const pos = s.position[k];
  const [target, move] = useState(
    () =>
      resume?.n || u.route.n ||
      t?.posts.find((p) => p.no === u.route.no)?.n ||
      t?.posts.find((p) => p.no === pos?.no)?.n ||
      pos?.n ||
      1,
  );
  const [focus, at] = useState(target),
    [po, only] = useState(resume?.po || false);
  const [error, setErr] = useState(''),
    [fetching, wait] = useState(false),
    [reload, refresh] = useState(0);
  const [jumpId, nonce] = useState(0);
  const net = online && !local,
    here = s.archive[k],
    follow = s.follow.includes(k),
    count = t?.total || 0;
  const list = useRef<HTMLDivElement>(null),
    timer = useRef(0),
    quiet = useRef(false),
    current = useRef(target);
  const pin = useRef(resume?.no ?? (u.route.no || (!u.route.n ? pos?.no : undefined))),
    offset = useRef(resume?.offset ?? (u.route.no || u.route.n ? 0 : pos?.offset || 0));
  const places = useRef(new Map<number, Spot>());
  function savePlace() {
    const place = {n: current.current, no: pin.current, offset: offset.current, po, local};
    readingPlaces.set(u.route, place);
    return place;
  }
  const page = live ? livePage(target) : Math.ceil(target / 15);
  const pages = live ? t?.pages || 1 : Math.ceil(count / 15);
  const needs = live && !t?.loaded?.includes(page);
  const visible = (t?.posts || []).filter(
    (p) =>
      (live ? p.page === page : Math.ceil(p.n / 15) === page) && (!po || p.po) && !s.muted.includes(p.author),
  );
  const loc =
    visible.find((p) => p.no === pin.current) ||
    visible.find((p) => p.n === target) ||
    visible.find((p) => p.n >= target) ||
    visible[0];
  const range = live ? t?.loaded?.join(',') || '' : String(count);
  function nav(n: number, keep = false, keepPO = false) {
    const dest = Math.max(1, n);
    if (!keepPO && po && t?.posts.find((p) => p.n === dest)?.po !== true) only(false);
    offset.current = keep ? pos?.offset || 0 : 0;
    pin.current = keep ? pos?.no : undefined;
    move(dest);
    current.current = dest;
    at(dest);
    nonce((q) => q + 1);
  }
  function keep(p: Post, dy = 0, clicked = false) {
    current.current = p.n;
    at(p.n);
    pin.current = p.no;
    offset.current = Math.max(0, Math.round(dy));
    savePlace();
    if (u.screen !== 0 && !clicked) return;
    edit(
      (prev) => ({
        position: {
          ...prev.position,
          [k]: { no: p.no, n: p.n, offset: Math.max(0, Math.round(dy)), t: Date.now() },
        },
      }),
      true,
    );
  }
  useEffect(() => {
    let liveRequest = true;
    if (!live || !net) {
      setErr('');
      wait(false);
      return;
    }
    setErr('');
    wait(true);
    void loadPage(k, page)
      .then((x) => {
        if (!liveRequest) return;
        if (!x.loaded?.includes(page)) throw Error('未能加载该页');
        const link = { ...x, posts: [x.posts[0]], loaded: [] };
        edit((old) => ({ links: { ...old.links, [k]: link }, lastSeen: { ...old.lastSeen, [k]: x.total } }));
      })
      .catch((e) => {
        if (liveRequest) setErr(e.message);
      })
      .finally(() => {
        if (liveRequest) wait(false);
      });
    return () => {
      liveRequest = false;
    };
  }, [k, live, net, page, reload]);
  useLayoutEffect(() => {
    if (!list.current || !loc || needs || (!net && target > count)) return;
    const el = list.current.querySelector<HTMLElement>('[data-no="' + loc.no + '"]');
    if (!el) return;
    quiet.current = true;
    list.current.scrollTop = el.offsetTop + offset.current;
    keep(loc, offset.current);
    const id = requestAnimationFrame(() =>
      requestAnimationFrame(() => {
        quiet.current = false;
      }),
    );
    return () => {
      cancelAnimationFrame(id);
    };
  }, [k, page, jumpId, po, needs, range, net]);
  const lastNet = useRef(net);
  useLayoutEffect(() => {
    if (lastNet.current === net) return;
    lastNet.current = net;
    const prev = peek().s.position[k];
    if (prev && u.screen === 0) nav(t?.posts.find((p) => p.no === prev.no)?.n || prev.n, true, true);
  }, [net]);
  useEffect(() => () => clearTimeout(timer.current), []);
  const [manualScroll, interact] = useState(false);
  const onScroll = () => {
    if (quiet.current) return;
    const el = list.current;
    if (!el) return;
    const y = el.scrollTop;
    const nodes = Array.from(el.querySelectorAll<HTMLElement>('[data-no]'));
    const block = nodes.filter((e) => e.offsetTop <= y + 8).at(-1) || nodes[0];
    const p = visible.find((p) => p.no === Number(block?.dataset.no));
    if (p && (u.screen === 0 || manualScroll)) keep(p, y - block.offsetTop, true);
  };
  const connect = () => u.show('阅读来源', <Connection k={k} local={local} change={setLocal} />);
  const back = (
    <IconButton label="返回" onClick={u.back}>
      <ChevronLeft size={26} />
    </IconButton>
  );
  if (!t)
    return (
      <>
        <Title title={live ? 'X 岛 · No.' + liveNo(k) : '本机归档'} />
        <div className="scroll">
          <Empty
            icon={fetching ? <RefreshCw className="spin" /> : <CloudOff />}
            title={net ? error || '正在打开…' : '本机没有这条串的副本'}
            desc={net ? '' : '恢复联网后可继续阅读。'}
          >
            <button
              className="soft"
              disabled={fetching}
              onClick={() => (net ? refresh((n) => n + 1) : connect())}
            >
              {net ? '重试' : '阅读来源'}
            </button>
          </Empty>
        </div>
      </>
    );
  const jump = (byPage = false) => u.show(`${focus}/${count} 楼 · ${page}/${pages} 页`, <Jump t={t} n={focus} go={nav} byPage={byPage} />);
  const quote = (n: number) => {
    savePlace();
    u.go({name:'reader', key:k, n, no:t.posts.find((p) => p.n === n)?.no, returnFloor:focus, local});
  };
  const reply = (ref?:number) => t.origin === 'import' ? relink(u,t) : u.go({name:'compose', key:k, ref});
  const postActions = (p: Post) =>
    u.show(
      '第 ' + p.n + ' 楼',
      <>
        <Row icon={<Reply />} label={t.origin === 'import' ? '接回原串' : '引用回复'} go={() => reply(p.no)} />
        <Row icon={<Bookmark />} label="命名书签" go={() => u.show('楼层书签', <MarkEditor t={t} p={p} />)} />
        <Row
          icon={<Copy />}
          label="复制文字"
          go={() => {
            copyText(p.body, u.tip);
            u.close();
          }}
        />
        <Row
          icon={<UserRoundX />}
          label={'屏蔽 ' + p.author}
          hint="可在「我的」中解除"
          alert
          go={() => {
            edit({ muted: toggle(s.muted, p.author) });
            u.close();
          }}
        />
      </>,
    );
  const next = (delta: number) => {
    const key = po ? -page : page;
    if (loc && !needs) {
      places.current.delete(key);
      places.current.set(key, savePlace());
      if (places.current.size > 32) places.current.delete(places.current.keys().next().value!);
    }
    const to = page + delta;
    const prev = places.current.get(po ? -to : to);
    nav(prev?.n ?? (to <= 1 ? 1 : live ? 2 + (to - 1) * 19 : 1 + (to - 1) * 15), false, true);
    if (prev) {
      pin.current = prev.no;
      offset.current = prev.offset;
    }
  };
  const firstLocal = live ? here?.loaded?.[0] || 1 : 1;
  const endIsMissing = !net && (needs || target > count);
  return (
    <>
      <header className="bar readHeader">
        {back}
        <button className="readCaption grow" onClick={() => jump()}>
          <b>{t.title}</b>
          <small>
            {t.board} · No.{t.id}
          </small>
        </button>
        <IconButton
          label={follow ? '取消订阅' : '订阅追更'}
          className={follow ? 'followed' : ''}
          onClick={() => {
            subscribeKey(k);
            u.tip(follow ? '已取消订阅' : '已订阅');
          }}
        >
          <Star size={21} fill={follow ? 'currentColor' : 'none'} />
        </IconButton>
        <IconButton
          label={here ? '管理归档' : '保存归档'}
          className={here ? 'blue' : ''}
          onClick={() => (here ? u.show('本机归档', <ChooseArchive k={k} />) : archiveNow(u, k))}
        >
          {busy[k] ? (
            <RefreshCw className="spin" />
          ) : here ? (
            <CloudCheck size={23} />
          ) : (
            <CloudDownload size={23} />
          )}
        </IconButton>
        <IconButton label="串菜单" onClick={() => u.show('串操作', <ThreadActions k={k} reader />, true)}>
          <Ellipsis size={22} />
        </IconButton>
      </header>
      <div className="readerFilters">
        <button onClick={connect} className={net ? 'statusLight' : 'statusMuted'}>
          {net ? fetching ? <RefreshCw className="spin" /> : <span className="statusI" /> : <WifiOff />}
          {!net ? '本机副本' : t.origin === 'live' ? 'X 岛在线' : t.origin === 'import' ? '本机导入' : '体验区'}
          <ChevronDown size={13} />
        </button>
        <span className="grow" />
        {u.route.returnFloor && <button className="quoteReturn" onClick={u.back}>↩ 回到 {u.route.returnFloor} 楼</button>}
        <button
          className={'poButton ' + (po ? 'blue' : '')}
          aria-pressed={po}
          onClick={() => {
            if (!po) places.current.set(page, savePlace());
            const prior = po ? places.current.get(page) : undefined;
            pin.current = prior?.no;
            move(prior?.n || focus);
            only(!po);
            offset.current = prior?.offset || 0;
          }}
        >
          只看 PO <Switch checked={po} />
        </button>
      </div>
      {error && net && (
        <button className="warnline" onClick={() => refresh((x) => x + 1)}>
          {error} · 重试
        </button>
      )}
      <div
        className="scroll posts"
        ref={list}
        onScroll={onScroll}
        onWheel={() => interact(true)}
        onTouchStart={() => interact(true)}
      >
        {endIsMissing ? (
          <Empty title="这一页还没存到本机" desc="原位置已保留，恢复联网可接着读。">
            <button className="soft" onClick={() => nav(firstLocal === 1 ? 1 : 2 + (firstLocal - 1) * 19)}>
              看已保存的楼层
            </button>
            <button className="moreBtn" onClick={connect}>
              切换来源
            </button>
          </Empty>
        ) : needs ? (
          <Empty
            title={fetching ? '正在读取第 ' + page + ' 页' : '本页尚未就绪'}
            icon={<RefreshCw className={fetching ? 'spin' : ''} />}
          />
        ) : (
          <>
            {page > 1 && (
              <button className="pageEdge" onClick={() => next(-1)}>
                <ArrowUp size={14} />
                上一页
              </button>
            )}
            {visible.map((p) => {
              const marked = s.marks.some((m) => m.key === k && m.no === p.no);
              const ref = p.ref || Number(p.body.match(/>>\s*(?:No\.)?(\d{4,12})/i)?.[1]);
              return (
                <article key={p.no} data-no={p.no} className={'post ' + (u.route.no === p.no ? 'found' : '')}>
                  <div className="postMeta">
                    <b className={p.po ? 'blue' : ''}>{p.author}</b>
                    {p.po && <i>PO</i>}
                    <span>{p.time}</span>
                    <div className="grow" />
                    <button onClick={() => jump()}>{p.n} 楼</button>
                    <IconButton
                      label={marked ? '编辑书签' : '添加书签'}
                      className={marked ? 'blue' : ''}
                      onClick={() => u.show('楼层书签', <MarkEditor t={t} p={p} />)}
                    >
                      <Bookmark size={17} fill={marked ? 'currentColor' : 'none'} />
                    </IconButton>
                  </div>
                  {p.n === 1 && !t.intro.startsWith(t.title) && <h2>{t.title}</h2>}
                  {ref > 0 && <QuoteLink no={ref} t={t} jump={quote} />}
                  <div className="text" style={{ fontSize: s.font, lineHeight: s.line }}>
                    {ref ? p.body.replace(/>>\s*(?:No\.)?\d{4,12}/i, '').trim() : p.body}
                  </div>
                  {!s.noPics && p.photo && (
                    <button
                      className="postImage"
                      onClick={() =>
                        u.show('查看图片', <Photo id={p.photo} alt={t.title} cls="fullImage" />, true)
                      }
                    >
                      <Photo id={p.photo} alt={t.title} />
                    </button>
                  )}
                  <footer>
                    <button onClick={() => copyText('>>No.' + p.no, u.tip)}>No.{p.no}</button>
                    <div className="grow" />
                    <button className="quickReply" onClick={() => reply(p.no)}>
                      <Reply size={15} />
                      {t.origin === 'import' ? '接回原串' : '引用回复'}
                    </button>
                    <IconButton label="楼层操作" onClick={() => postActions(p)}>
                      <Ellipsis size={18} />
                    </IconButton>
                  </footer>
                </article>
              );
            })}
            {!visible.length && (
              <Empty title={po ? '本页没有 PO 发言' : '本页已全部屏蔽'}>
                <button className="soft" onClick={() => only(false)}>
                  查看全部
                </button>
              </Empty>
            )}
            {page < pages ? (
              <button className="pageEdge" onClick={() => next(1)}>
                下一页
                <ArrowDown size={14} />
              </button>
            ) : (
              <p className="ending">已读到最后一楼</p>
            )}
            <div className="tailSpace" />
          </>
        )}
      </div>
      <div className="readingProgress">
        <i style={{ width: Math.min(100, (focus * 100) / count) + '%' }} />
      </div>
      <div className="readerFoot">
        <button className="replyBox" onClick={() => reply()}>
          {t.origin === 'import' ? '接回原串' : net ? '写回复' : '写草稿'}
        </button>
        <IconButton label="串内搜索" onClick={() => u.go({ name: 'search', key: k })}>
          <Search size={20} />
        </IconButton>
        <button className="pageNum" onClick={() => jump()} aria-label="跳转楼层">
          <b>{focus}</b>
          <span>/{Math.max(focus, count)} 楼</span>
          <ChevronDown size={12} />
        </button>
        <IconButton label="上一页" disabled={page <= 1} onClick={() => next(-1)}>
          <ChevronLeft size={20} />
        </IconButton>
        <button className="pageJump" aria-label="跳转页码" onClick={() => jump(true)}>{page}/{pages} 页</button>
        <IconButton label="下一页" disabled={page >= pages} onClick={() => next(1)}>
          <ChevronRight size={20} />
        </IconButton>
      </div>
    </>
  );
}

export function Compose() {
  const u = useUI(),
    { s, online, device } = useRun(),
    k = u.route.key,
    ref = u.route.ref,
    t = k ? meta(k) : null;
  const live = k ? !!liveNo(k) : u.route.from ? u.route.from === 'live' : s.origin === 'live',
    target = k || (live ? 'new-live' : 'new');
  const quoted = t ? view(target)?.posts.find((p) => p.no === ref) : null;
  const slot = target + ':' + (ref || 0);
  const body = s.drafts['body:' + slot] || '',
    title = s.drafts['title:' + slot] || '';
  const choices = live ? boards : ['综合版1', '宠物', '美食', '摄影', '创作', '规则怪谈', '技术宅'];
  const [board, pick] = useState(
    s.drafts['board:' + slot] || (choices.includes(s.board) ? s.board : choices[0]),
  );
  const [pending, send] = useState(false);
  const [error, warn] = useState('');
  const box = useRef<HTMLTextAreaElement>(null);
  function save(kind: string, val: string) {
    edit((old) => ({ drafts: { ...old.drafts, [kind + ':' + slot]: val } }), true);
  }
  function clean() {
    edit((old) => {
      const drafts = { ...old.drafts };
      for (const kind of ['body', 'board', 'title']) delete drafts[kind + ':' + slot];
      return { drafts };
    });
  }
  const message = (ref ? '>>No.' + ref + '\n' : '') + body.trim();
  async function publish() {
    if (!body.trim() || !online || pending) return;
    if (k && !t) {
      warn('原串尚未加载，请先打开原串再回复。');
      return;
    }
    if (live) {
      if (!native) {
        u.show(
          '转到原站发布',
          <div className="formBody">
            <p>网页预览没有登录权限。请复制内容，在 X 岛登录并检查后自行发布。草稿会保留。</p>
            <button className="soft wide" onClick={() => copyText(message, u.tip)}>
              复制内容
            </button>
            <a
              className="primary wide"
              href={
                t ? 'https://www.nmbxd1.com/t/' + t.id : 'https://www.nmbxd1.com/f/' + encodeURIComponent(board)
              }
              target="_blank"
              rel="noreferrer"
            >
              前往 X 岛<ExternalLink size={16} />
            </a>
          </div>,
        );
        return;
      }
      if (device.selected < 0) {
        u.go({ name: 'cookies' });
        return;
      }
      send(true);
      warn('');
      try {
        const result = await ask('post', { thread: t?.id || 0, board, title, body: message });
        if (result.success) {
          clean();
          u.back();
          u.tip('已发布到 X 岛');
        } else if (result.text) warn(result.text);
      } catch (e) {
        warn((e as Error).message);
      } finally {
        send(false);
      }
      return;
    }
    const number = Date.now();
    const p: Post = {
      no: number,
      body: body.trim(),
      po: !k || t?.origin === 'self',
      n: k ? (view(k)?.total || 0) + 1 : 1,
      time: '刚刚',
      author: 'IslandR',
      ref,
    };
    if (k) {
      edit((s) => ({
        replies: { ...s.replies, [k]: [...(s.replies[k] || []), p] },
        position: { ...s.position, [k]: { no: number, n: p.n, t: Date.now() } },
      }));
      clean();
      u.back();
      u.tip('试发成功 · 仅本机可见');
    } else {
      const id = 's' + number;
      const own: Thread = {
        id: number,
        key: id,
        origin: 'self',
        title: title.trim() || p.body.slice(0, 26),
        board,
        author: p.author,
        posts: [p],
        time: '刚刚',
        intro: p.body,
        total: 1,
        tags: ['试发'],
      };
      edit((s) => ({ own: [own, ...s.own], board: '时间线', origin: 'demo' }));
      snapshot(own);
      clean();
      u.go({ name: 'home' });
      u.tip('已在体验区试发并归档');
    }
  }
  return (
    <>
      <Title title={(t ? '回复串' : '发新串') + ' · ' + (live ? 'X 岛' : '体验区')}>
        <button className="primary compact" disabled={!body.trim() || !online || pending} onClick={publish}>
          {pending
            ? '发送中…'
            : !online
              ? '已暂存'
              : live
                ? native && device.selected < 0
                  ? '选择饼干'
                  : native
                    ? '发布'
                    : '去原站'
                : '试发'}
        </button>
      </Title>
      <div className="scroll composeBody">
        {t ? (
          <div className="brief">
            <b>{t.title}</b>
            <small>
              {t.board} · No.{t.id}
            </small>
          </div>
        ) : (
          <div className="row spaced boardSelect">
            <b>版块</b>
            <select
              aria-label="选择版块"
              value={board}
              onChange={(e) => {
                pick(e.target.value);
                save('board', e.target.value);
              }}
            >
              {choices.map((x) => (
                <option key={x}>{x}</option>
              ))}
            </select>
          </div>
        )}
        {ref && (
          <div className="quoteLink">
            <span>» No.{ref}</span>
            <b>{quoted?.body || '引用回复'}</b>
          </div>
        )}
        {!t && (
          <input
            className="composeTitle"
            placeholder="标题（可选）"
            maxLength={60}
            value={title}
            onChange={(e) => save('title', e.target.value)}
          />
        )}
        <textarea
          autoFocus={!!t}
          ref={box}
          placeholder={t ? '想说点什么？' : '和岛民们分享点什么…'}
          value={body}
          maxLength={3000}
          onChange={(e) => save('body', e.target.value)}
        />
        <div className="row toolRow">
          <IconButton
            label="颜文字"
            onClick={() =>
              u.show(
                '常用颜文字',
                <div className="tags">
                  {['( ﾟ∀。)', '( ´∀｀)', '(つд⊂)', '(σﾟ∀ﾟ)σ', '| ω・´)', '( ´_ゝ｀)'].map((x) => (
                    <button
                      key={x}
                      onClick={() => {
                        save('body', (body + x).slice(0, 3000));
                        u.close();
                        box.current?.focus();
                      }}
                    >
                      {x}
                    </button>
                  ))}
                </div>,
              )
            }
          >
            <Smile size={21} />
          </IconButton>
          <button
            className="tiny"
            disabled={!body}
            onClick={() => {
              clean();
              u.tip('已清空草稿');
            }}
          >
            清空
          </button>
          <span className="grow" />
          <small>
            {body ? '草稿已暂存 · ' : ''}
            {body.length}/3000
          </small>
        </div>
        {live && native && (
          <Row
            icon={<UserRound />}
            label={device.names[device.selected] || '选择发言饼干'}
            go={() => u.go({ name: 'cookies' })}
          />
        )}
        <p className="note">
          {!online
            ? '离线时自动保存草稿，恢复网络后由你确认发送。'
            : live
              ? native
                ? '将通过手机直连 X 岛，发布前需要再次确认。'
                : '仅保存本机草稿，实际发表需转到 X 岛。'
              : '体验区试发仅保存在这台设备，不会发送到 X 岛。'}
        </p>
        {error && (
          <p className="note red" role="alert">
            {error}
          </p>
        )}
      </div>
    </>
  );
}
