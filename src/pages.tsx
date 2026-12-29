import {
  Archive,
  ArrowUpRight,
  BellRing,
  BookOpen,
  Bookmark,
  Check,
  CheckCheck,
  ChevronRight,
  CircleCheck,
  CircleHelp,
  Cloud,
  CloudOff,
  Compass,
  Cookie,
  Download,
  Ellipsis,
  FileCode2,
  FileDown,
  FileJson,
  FolderInput,
  Globe2,
  LayoutGrid,
  ListFilter,
  Mail,
  MessageCircle,
  MonitorSmartphone,
  Moon,
  Pause,
  Pencil,
  RefreshCw,
  Search as SearchIcon,
  Settings2,
  Ship,
  SlidersHorizontal,
  Smartphone,
  Star,
  Sun,
  WifiOff,
  X,
} from 'lucide-react';
import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  LivePost,
  Post,
  Thread,
  ago,
  boards,
  demoBoards,
  demos,
  describe,
  firstUnread,
  focusList,
  liveNo,
  native,
  portable,
  shown,
  stock,
  toThread,
} from './model';
import { ChooseArchive, ThreadActions, archiveNow, copyText } from './reading';
import {
  ask,
  cancel,
  checkNow,
  edit,
  loadPage,
  markRead,
  meta,
  offline,
  peek,
  readBoard,
  registerListing,
  remember,
  saveLocal,
  snapshot,
  subscribeKey,
  useRun,
  view,
} from './runtime';
import { fromFile } from './transfer';
import {
  BellButton,
  Brand,
  Empty,
  IconButton,
  Photo,
  Pick,
  Row,
  SourceBtn,
  Switch,
  TabsButton,
  Title,
  useUI,
} from './ui';
export function Source() {
  const { s, online, physical } = useRun(),
    u = useUI();
  const choose = (live: boolean) => {
    if (!physical) return u.tip('设备未联网');
    offline(false);
    edit({ origin: live ? 'live' : 'demo', board: live ? boards[0] : '时间线' });
    u.go({ name: 'home' });
  };
  return (
    <div>
      <Row
        icon={<Compass />}
        label="体验区"
        hint="用虚构帖子体验发串、回复、追更"
        tail={online && s.origin === 'demo' ? <Check /> : null}
        go={() => choose(false)}
      />
      <Row
        icon={<Globe2 />}
        label="X 岛在线"
        hint={native ? '直连 X 岛，使用本机选中的饼干' : '匿名读取公开版块，预览不接收饼干'}
        go={() => choose(true)}
        tail={online && s.origin === 'live' ? <Check /> : null}
        disabled={portable}
      />
      <Row
        icon={<CloudOff />}
        label="离线阅读"
        hint="停止联网，留在已存的楼层"
        go={() => {
          offline(true);
          u.close();
        }}
        tail={!online ? <Check /> : null}
      />
      {portable && <p className="note">单文件离线版仅提供体验区和本机内容。安装安卓版可读取在线串。</p>}
    </div>
  );
}
export function Boards() {
  const u = useUI(),
    { s, online } = useRun();
  return (
    <div>
      <Row icon={<CloudOff />} label="离线阅读" hint="暂停联网，只看已存内容" go={() => { offline(true); u.close(); }} />
      {(portable ? ['demo'] as const : ['live', 'demo'] as const).map((o) => (
        <section className="block" key={o}>
          <h3>{o === 'demo' ? '体验区 · 虚构示例' : 'X 岛在线 · 公开版块'}</h3>
          <div className="choices">
            {(o === 'demo' ? demoBoards : boards).map((b) => (
              <button
                key={b}
                className={online && s.origin === o && s.board === b ? 'chosen' : ''}
                disabled={portable && o === 'live'}
                onClick={() => {
                  if (!peek().physical) return u.tip('暂时没有网络');
                  const enter = () => {
                    offline(false);
                    edit({ origin: o, board: b });
                    u.go({ name: 'home' });
                  };
                  if (peek().sim) u.show('恢复联网？', <Row label="恢复并进入" hint="退出离线阅读后，已开启的查新也会恢复。" icon={<Globe2 />} go={enter} />);
                  else enter();
                }}
              >
                {b}
              </button>
            ))}
          </div>
        </section>
      ))}
      {portable && <p className="note">离线版只含虚构示例和本机内容。安卓版可直连 X 岛。</p>}
    </div>
  );
}
function Banner() {
  const u = useUI(),
    { s, online } = useRun();
  const key = Object.entries(s.position)
    .filter(([k]) => shown(s, k) && meta(k) && !s.hidden.includes(k) && (online || s.archive[k]))
    .sort((a, b) => b[1].t - a[1].t)[0]?.[0];
  const t = meta(key);
  if (!t) return null;
  const pos = s.position[key],
    m = s.messages.find((a) => a.key === key && !a.read);
  return (
    <button className="banner" onClick={() => u.open(key)} aria-label={'继续阅读 ' + t.title}>
      <span className="bannerK">
        <BookOpen size={15} />
        继续阅读
      </span>
      <strong>{t.title}</strong>
      <span className="bannerSub">
        读到 {pos.n} 楼{m && online ? <em>+{m.add} 新回复</em> : s.archive[key] ? <em>已归档</em> : null}
      </span>
      <span className="readProgress">
        <i style={{ width: Math.min(100, (100 * pos.n) / t.total) + '%' }} />
      </span>
    </button>
  );
}
export function ThreadCell({ t, rank }: { t: Thread; rank?: number }) {
  const u = useUI(),
    { s, busy } = useRun();
  const k = t.key,
    stored = s.archive[k],
    following = s.follow.includes(k);
  const actions = () => u.show('串操作', <ThreadActions k={k} />);
  const timer = useRef(0),
    held = useRef(false);
  function stop() {
    clearTimeout(timer.current);
  }
  return (
    <article className="cell">
      <div className="meta">
        <span
          className={
            'topic c' + (t.board === '宠物' ? 1 : t.board === '规则怪谈' ? 2 : t.board === '摄影' ? 3 : 0)
          }
        >
          {t.board}
        </span>
        <span className="hash">{t.author}</span>
        <i /> <span>{t.time}</span>
        <div className="grow" />
        <IconButton label="更多操作" onClick={actions}>
          <Ellipsis size={20} />
        </IconButton>
      </div>
      <button
        className="bodyTap"
        onPointerDown={(e) => {
          held.current = false;
          if (e.pointerType === 'touch')
            timer.current = window.setTimeout(() => {
              held.current = true;
              actions();
            }, 550);
        }}
        onPointerUp={stop}
        onPointerCancel={stop}
        onPointerMove={(e) => {
          if (Math.abs(e.movementY) > 5) stop();
        }}
        onContextMenu={(e) => {
          e.preventDefault();
          actions();
        }}
        onClick={() => {
          if (!held.current) u.open(k);
          held.current = false;
        }}
      >
        <span className="copy grow">
          {(t.origin !== 'live' || !t.intro.replace(/\s/g, ' ').startsWith(t.title)) && (
            <strong>
              {rank && <em className="rank">{rank} </em>}
              {t.title}
            </strong>
          )}
          <span className={'summary ' + (t.origin === 'live' ? 'multi' : '')}>{t.intro}</span>
        </span>
        {!s.noPics && t.photo && <Photo id={t.photo} alt={t.title} />}
      </button>
      <footer>
        <button className="number" onClick={() => copyText('No.' + t.id, u.tip)}>
          No.{t.id}
        </button>
        <div className="grow" />
        <button className="quickReply" onClick={() => t.origin === 'import' ? u.open(k) : u.go({name:'compose',key:k})}>
          <MessageCircle />
          {t.origin === 'import' ? '读串' : (Math.max(0, t.total - 1) + (s.replies[k]?.length || 0)) + ' 回复'}
        </button>
        <button
          aria-label={following ? '取消订阅' : '订阅'}
          className={following ? 'on' : ''}
          onClick={() => {
            subscribeKey(k);
            u.tip(following ? '已取消订阅' : '已订阅，可在追更页查看');
          }}
        >
          <Star fill={following ? 'currentColor' : 'none'} />
        </button>
        <button
          className={stored ? 'on' : ''}
          onClick={() => (stored ? u.show('本机归档', <ChooseArchive k={k} />) : archiveNow(u, k))}
          title="保存到本机"
        >
          {stored ? <CircleCheck /> : <Archive />}
          {busy[k] ? '保存中' : stored ? '已归档' : '归档'}
        </button>
      </footer>
    </article>
  );
}
type FeedLocation = { page: number; count: number; at: number; top: number; items: Thread[] };
const feedLocations = new Map<string, FeedLocation>();
export function Home() {
  const { s, online, device } = useRun(),
    u = useUI();
  const place = [u.screen, s.origin, s.board, online, s.own.length, device.selected].join(':');
  return <BoardFeed key={place} place={place} />;
}
function BoardFeed({ place }: { place: string }) {
  const { s, online } = useRun(),
    u = useUI();
  const cache = useRef(feedLocations.get(place)).current;

  const demo = s.origin === 'demo';
  const [list, setList] = useState<Thread[]>(cache?.items || []),
    [loading, wait] = useState(false),
    [err, error] = useState(''),
    [page, setPage] = useState(cache?.page || 1),
    [retry, refresh] = useState(0);
  const scroll = useRef<HTMLDivElement>(null),
    tabs = useRef<HTMLDivElement>(null);
  const [count, more] = useState(cache?.count || 12);
  const categories = demo ? demoBoards : boards;
  const stateRef = useRef<FeedLocation>({ page, count, items: list, at: cache?.at || 0, top: cache?.top || 0 });
  stateRef.current = { ...stateRef.current, page, count, items: list };
  React.useLayoutEffect(() => {
    const el = scroll.current;
    if (el && cache) el.scrollTop = cache.top;
    return () => {
      if (el) feedLocations.set(place, { ...stateRef.current, top: el.scrollTop });
      while (feedLocations.size > 28) feedLocations.delete(feedLocations.keys().next().value!);
    };
  }, []);
  useEffect(() => {
    tabs.current
      ?.querySelector('button[aria-pressed=true]')
      ?.scrollIntoView({ block: 'nearest', inline: 'nearest' });
  }, [s.board, demo]);
  useEffect(() => {
    if (demo || !online) return;
    if (
      !retry &&
      cache?.page === page &&
      cache.items.length &&
      Date.now() - cache.at < 90000 &&
      list === cache.items
    )
      return;
    let alive = true;
    wait(true);
    error('');
    readBoard(s.board, page)
      .then((x) => {
        if (!alive) return;
        const things = x.items.map((p) => toThread(p, s.board));
        registerListing(things);
        stateRef.current.at = Date.now();
        setList(things);
      })
      .catch((e) => {
        if (alive) error(e.message);
      })
      .finally(() => {
        if (alive) wait(false);
      });
    return () => {
      alive = false;
    };
  }, [demo, s.board, online, page, retry]);
  const sample = s.own.concat(demos.slice(1), demos[0]);
  const feed = (
    online
      ? demo
        ? s.board === '热榜'
          ? [...sample].sort((a, b) => b.total - a.total)
          : sample.filter((t) => s.board === '时间线' || t.board === s.board)
        : list
      : Object.values(s.archive)
  ).filter((t) => shown(s, t.key) && !s.hidden.includes(t.key) && !s.muted.includes(t.author));
  function choose(b: string) {
    setPage(1);
    edit({ board: b });
    if (b === s.board) {
      refresh((n) => n + 1);
      scroll.current?.scrollTo({ top: 0, behavior: 'smooth' });
    }
  }
  return (
    <>
      <header className="bar mainBar">
        <button className="brandBtn" onClick={() => u.show('浏览来源', <Source />)}>
          <Brand />
        </button>
        <SourceBtn />
        <div className="grow" />
        <IconButton label="搜索" onClick={() => u.go({ name: 'search' })}>
          <SearchIcon size={23} />
        </IconButton>
        <TabsButton />
        <BellButton />
      </header>
      {online && (
        <div className="boardBar">
          <div className="boardScroll" ref={tabs}>
            {categories.map((b) => (
              <button key={b} aria-pressed={s.board === b} onClick={() => choose(b)}>
                {b}
              </button>
            ))}
          </div>
          <IconButton label="全部版块" onClick={() => u.show('选择版块', <Boards />, true)}>
            <LayoutGrid size={20} />
          </IconButton>
        </div>
      )}
      <div className="scroll" ref={scroll}>
        {(!online || (demo && s.board === '时间线') || (!demo && page === 1 && s.board === boards[0])) && (
          <Banner />
        )}
        {!demo && online && (
          <div className="liveNote">
            <span>
              {' '}
              X 岛 · {native ? '直连' : '公开文字'} · 第 {page} 页
            </span>
            <button onClick={() => refresh((x) => x + 1)}>
              <RefreshCw size={14} />
              刷新
            </button>
          </div>
        )}
        {online && !demo && (loading || err) ? (
          <Empty
            icon={loading ? <RefreshCw className="spin" /> : <CloudOff />}
            title={loading ? '正在读取版块' : err}
            desc={loading ? '请稍候，连续请求会自动间隔。' : '可以改看本机归档。'}
          >
            {!loading && (
              <button className="soft" onClick={() => refresh((n) => n + 1)}>
                重试
              </button>
            )}
          </Empty>
        ) : (
          <>
            {feed.slice(0, count).map((t, i) => (
              <ThreadCell key={t.key} t={t} rank={s.board === '热榜' ? i + 1 : undefined} />
            ))}
            {!feed.length && <Empty title="这里还没有串" desc="换个版块或看看本机归档。" />}
            {feed.length > count ? (
              <button className="moreBtn" onClick={() => more((n) => n + 12)}>
                加载更多
              </button>
            ) : !demo && online ? (
              <div className="paginate">
                <button
                  disabled={page <= 1}
                  onClick={() => {
                    setPage((p) => p - 1);
                    scroll.current?.scrollTo(0, 0);
                  }}
                >
                  上一页
                </button>
                <span>第 {page} 页</span>
                <button
                  disabled={page >= 100}
                  onClick={() => {
                    setPage((p) => p + 1);
                    scroll.current?.scrollTo(0, 0);
                  }}
                >
                  下一页
                </button>
              </div>
            ) : (
              <p className="ending">已经到底啦</p>
            )}
          </>
        )}
      </div>
    </>
  );
}
export function Tabs() {
  const u = useUI(),
    { s } = useRun();
  if (!s.tabs.some((k) => shown(s, k)))
    return <Empty title="暂无标签页" desc="打开一条串后可在这里来回切换。" />;
  return (
    <div>
      {s.tabs
        .filter((k) => shown(s, k))
        .map((k) => {
          const t = meta(k);
          return t ? (
            <div className="row listRow" key={k}>
              <button className="grow" onClick={() => u.open(k)}>
                <strong>{t.title}</strong>
                <small>
                  {describe(t)} · 读到 {s.position[k]?.n || 1} 楼
                </small>
              </button>
              <IconButton label="关闭标签" onClick={() => edit({ tabs: s.tabs.filter((key) => key !== k) })}>
                <X size={18} />
              </IconButton>
            </div>
          ) : null;
        })}
    </div>
  );
}
export function Thumb({ t }: { t: Thread }) {
  const { s } = useRun();
  return (
    <span className="thumb">
      {t.photo && !s.noPics ? (
        <Photo id={t.photo} />
      ) : (
        <div className={'bookCover ' + (t.id % 2 ? 'warm' : 'cool')}>
          <i />
          <span>{t.title.slice(0, 5)}</span>
        </div>
      )}
    </span>
  );
}
export function LibraryItem({ t, follow = false }: { t: Thread; follow?: boolean }) {
  const { s, busy, online } = useRun(),
    u = useUI(),
    k = t.key;
  const loc = s.archive[k],
    p = s.position[k];
  const add = Math.max(0, (meta(k)?.total || 0) - (loc?.total || Infinity));
  const msg = s.messages.find((m) => !m.read && m.key === k);
  const manual = t.origin === 'live' && loc && (loc.loaded?.length || 0) < (t.pages || 1);
  return (
    <article className="entry">
      <button className="entryMain" onClick={() => u.open(k)}>
        <Thumb t={t} />
        <div className="grow">
          <b>{t.title}</b>
          <span>
            {t.board} <i>·</i>{' '}
            {t.origin === 'live' && loc
              ? '已存 ' + (loc.loaded?.length || 0) + ' / ' + (t.pages || 1) + ' 页'
              : (loc?.total || t.total) + ' 楼'}{' '}
            {loc && <Cloud className="ok" size={14} />}
          </span>
          <span className="progressRow">
            <em>
              <i style={{ width: Math.min(100, ((p?.n || 0) * 100) / t.total) + '%' }} />
            </em>
            {p ? '读到 ' + p.n + ' 楼' : '未读'}
          </span>
        </div>
      </button>
      <div className="entryRight">
        <IconButton label="归档串操作" onClick={() => u.show('串操作', <ThreadActions k={k} />)}>
          <Ellipsis size={19} />
        </IconButton>
        {busy[k] ? (
          <button className="pill" onClick={() => cancel(k)}>
            暂停
          </button>
        ) : follow && msg ? (
          <button className="pill" onClick={() => u.open(k)}>
            +{msg.add} 更新
          </button>
        ) : !loc ? (
          <button onClick={() => archiveNow(u, k)} className="tiny">
            <Archive size={14} />
            归档
          </button>
        ) : online && (add || manual) ? (
          <button className="tiny blue" onClick={() => archiveNow(u, k, true)}>
            <RefreshCw size={12} />
            {manual ? '续存' : '补 ' + add + ' 楼'}
          </button>
        ) : (
          <span className="smallOk">
            <CheckCheck size={15} />
            {online ? '已存' : '离线'}
          </span>
        )}
      </div>
    </article>
  );
}

export function ArchivesGraphic() {
  return (
    <svg className="boxIll" width="120" height="90" viewBox="0 0 120 90" fill="none" aria-hidden="true">
      <defs>
        <linearGradient id="front" x1=".3" x2="1" y2=".8">
          <stop stopColor="#78a8ff" />
          <stop offset="1" stopColor="#3568e4" />
        </linearGradient>
      </defs>
      <ellipse cx="60" cy="80" rx="49" ry="6" fill="#618bdb" opacity=".14" />
      <path d="m13 21 38 4 5 7 37 4-8 43-66-7Z" fill="#325dd2" />
      <g transform="rotate(-11 60 35)">
        <rect x="40" y="9" width="39" height="54" rx="4" fill="#ffae72" />
        <path d="M46 9v48" stroke="#ffdfac" strokeWidth="3" />
      </g>
      <g transform="rotate(8 70 34)">
        <rect x="47" y="13" width="44" height="53" rx="4" fill="#f9fdff" />
        <path d="M54 23h27m-27 5h21m-21 6h24" stroke="#bfd2fe" strokeWidth="2.6" strokeLinecap="round" />
      </g>
      <path d="m17 34 21 4 9 7 49 6-11 29-64-7Z" fill="#6090f7" />
      <path d="m21 72 7-35 74 8-11 33-6 2Z" fill="url(#front)" />
      <rect transform="rotate(6 47 49)" x="47" y="49" width="27" height="9" rx="2" fill="white" opacity=".95" />
      <path d="m51 54 18 2" stroke="#7397e7" strokeWidth="1.8" strokeLinecap="round" />
      <circle cx="96" cy="64" r="13" fill="#fff" />
      <circle cx="96" cy="64" r="11" fill="#26b790" />
      <path d="m91 64 4 4 6-8" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
      <path
        d="M23 10v9m-4.5-4.5h9M102 25v10m-5-5h10"
        stroke="#f9ad4b"
        strokeWidth="2.7"
        strokeLinecap="round"
      />
    </svg>
  );
}
export function Importer() {
  const u = useUI(),
    { online } = useRun();
  const [id, setId] = useState(''),
    [msg, setMsg] = useState('');
  async function save() {
    const a = id.match(/(?:\/t\/|No\.)?([0-9]{3,10})/i);
    if (!a || Number(a[1]) > 2147483647) return setMsg('串号格式不对');
    setMsg('读取原站第一页…');
    try {
      const t = await loadPage('x' + a[1]);
      snapshot(t);
      remember(t);
      u.show('本机归档', <ChooseArchive k={t.key} />);
    } catch (e) {
      setMsg((e as Error).message);
    }
  }
  return (
    <div className="formBody">
      <h3>从 X 岛保存</h3>
      <input
        value={id}
        onChange={(e) => setId(e.target.value)}
        placeholder="粘贴串链接或 No. 串号"
        disabled={!online || portable}
      />
      <button className="primary wide" onClick={save} disabled={!online || portable || !id}>
        保存第一页
      </button>
      <p className="note">先保存一页，再选择是否继续归档整串。</p>
      <h3>从文件导入</h3>
      <label className="importBtn">
        <FileJson size={19} />
        选择 JSON 归档
        <input
          type="file"
          accept=".json,application/json,text/plain"
          onChange={async (e) => {
            const f = e.currentTarget.files?.[0];
            if (!f) return;
            try {
              const t = await fromFile(f);
              snapshot(t);
              u.close();
              u.tip('已导入 ' + t.total + ' 楼');
            } catch (e) {
              setMsg((e as Error).message);
            }
          }}
        />
      </label>
      <p className="note">支持泊岛、nmb-reader 和 nmb-exporter 的 JSON。内容保存在本机，仅导入文字。</p>
      {msg && (
        <p role="status" className="note">
          {msg}
        </p>
      )}
    </div>
  );
}
export function ArchivePage() {
  const { s, online, busy } = useRun(),
    u = useUI();
  const [section, setSection] = useState(u.route.facet || '全部'),
    [tag, setTag] = useState(''),
    [sort, change] = useState('最近归档');
  const list = Object.values(s.archive)
    .filter((t) => shown(s, t.key))
    .sort((a, b) =>
      sort === '最近归档'
        ? s.added[b.key] - s.added[a.key]
        : sort === '楼层最多'
          ? b.total - a.total
          : (s.position[b.key]?.t || 0) - (s.position[a.key]?.t || 0),
    );
  const filtered = list.filter(
    (t) => !s.hidden.includes(t.key) && (!tag || (s.tags[t.key] || t.tags).includes(tag)),
  );
  const tags = [...new Set(list.flatMap((t) => s.tags[t.key] || t.tags))];
  const count = list.reduce((n, t) => n + t.posts.length + (s.replies[t.key]?.length || 0), 0);
  const updates = list.filter((t) => (meta(t.key)?.total || 0) > t.total);
  const byTime = Object.keys(s.position)
    .filter((k) => shown(s, k))
    .sort((a, b) => s.position[b].t - s.position[a].t)
    .map(meta)
    .filter(Boolean) as Thread[];
  return (
    <>
      <Title noBack title="本机归档">
        <IconButton label="搜索本机" onClick={() => u.go({ name: 'search', facet: '本机' })}>
          <SearchIcon size={22} />
        </IconButton>
        <IconButton label="导入归档" onClick={() => u.show('添加归档', <Importer />)}>
          <FolderInput size={23} />
        </IconButton>
      </Title>
      <div className="scroll">
        <div className="stats">
          <div className="statText">
            <span>
              <i /> {online ? '已保存在本机' : '离线可读'}
            </span>
            <div>
              <strong>{list.length}</strong> 串 <em /> <strong>{count.toLocaleString('en-US')}</strong> 楼
            </div>
            <button
              disabled={!online || !updates.length}
              onClick={() => u.show('补齐新楼', <Bulk keys={updates.map((t) => t.key)} />)}
            >
              {online && updates.length ? (
                <>
                  <RefreshCw size={13} />
                  {updates.length} 串有新楼
                  <ChevronRight size={14} />
                </>
              ) : (
                <>
                  <CheckCheck size={14} />
                  {online ? '归档已就绪' : '正在使用本机副本'}
                </>
              )}
            </button>
          </div>
          <ArchivesGraphic />
        </div>
        {Object.keys(busy).map((k) => (
          <button className="syncLine" key={k} onClick={() => cancel(k)}>
            <RefreshCw size={15} className="spin" />
            <span className="grow">
              {meta(k)?.title} · {busy[k]}
            </span>
            <Pause size={16} />
          </button>
        ))}
        <Pick
          list={['全部', '标签', '书签', '历史']}
          value={section}
          change={(x) => {
            setSection(x);
            setTag('');
          }}
          cls="underline"
        />
        {section === '标签' && (
          <div className="tags">
            {tags.map((x) => (
              <button key={x} className={tag === x ? 'chosen' : ''} onClick={() => setTag(tag === x ? '' : x)}>
                # {x}
              </button>
            ))}
          </div>
        )}
        {section === '书签' ? (
          <Marks />
        ) : (
          <>
            <div className="subhead">
              <span>
                {section === '历史' ? '最近阅读' : (tag || '已归档') + ' · ' + filtered.length + ' 串'}
              </span>
              {section !== '历史' && (
                <button
                  onClick={() =>
                    u.show(
                      '排列方式',
                      <>
                        {['最近归档', '最近阅读', '楼层最多'].map((q) => (
                          <Row
                            key={q}
                            icon={<ListFilter />}
                            label={q}
                            go={() => {
                              change(q);
                              u.close();
                            }}
                            tail={q === sort ? <Check /> : null}
                          />
                        ))}
                      </>,
                    )
                  }
                >
                  {sort}
                  <ListFilter size={16} />
                </button>
              )}
            </div>
            {(section === '历史' ? byTime : filtered).map((t) => (
              <LibraryItem key={t.key} t={t} />
            ))}
            {!filtered.length && section !== '历史' && (
              <Empty title="还没有归档" desc="在主串右下角点归档，或从 JSON 导入。">
                <button className="soft" onClick={() => u.show('添加归档', <Importer />)}>
                  导入归档
                </button>
              </Empty>
            )}
          </>
        )}
      </div>
    </>
  );
}
function Bulk({ keys }: { keys: string[] }) {
  const u = useUI(),
    [running, run] = useState(false);
  return (
    <div className="formBody">
      <p className="note">保留原来的阅读位置，只补新楼和缺页。联网保存时，请保持应用打开。</p>
      {keys.map((k) => (
        <p key={k}>{meta(k)?.title}</p>
      ))}
      <button
        className="primary wide"
        disabled={running}
        onClick={async () => {
          run(true);
          let failures = 0;
          for (const k of keys)
            try {
              await saveLocal(k, true);
            } catch {
              failures++;
            }
          u.close();
          u.tip(failures ? failures + ' 串未完成，请稍后重试' : '已补齐新楼');
        }}
      >
        {running ? '正在同步…' : '开始更新'}
      </button>
    </div>
  );
}
export function Marks({ only }: { only?: string }) {
  const { s } = useRun(),
    u = useUI();
  const items = s.marks.filter((m) => (only ? m.key === only : shown(s, m.key)));
  return (
    <>
      {items.map((m) => {
        const t = meta(m.key),
          p = view(m.key)?.posts.find((p) => p.no === m.no);
        return (
          <div className="row listRow markRow" key={m.key + m.no}>
            <Bookmark size={17} className="blue" fill="currentColor" />
            <button className="grow" onClick={() => u.open(m.key, m.no, p?.n)}>
              <strong>{m.note}</strong>
              <small>
                {t?.title} · {p ? p.n + ' 楼' : 'No.' + m.no}
              </small>
            </button>
            <IconButton label="删除书签" onClick={() => edit({ marks: s.marks.filter((x) => x !== m) })}>
              <X size={16} />
            </IconButton>
          </div>
        );
      })}
      {!items.length && <Empty title="还没有书签" desc="阅读时点击某一楼右侧的书签，可以给它起个名字。" />}
    </>
  );
}
function ImportSubscriptions() {
  const u = useUI(),
    { online } = useRun();
  const [pending, waiting] = useState(false);
  async function read() {
    if (!native) {
      u.show(
        '导入 X 岛订阅',
        <div className="formBody">
          <p className="note">
            请在 Android 版中输入自己的 X 岛订阅
            ID。原站订阅将与本机列表合并，单独提醒名单保持不变。网页预览不接收订阅 ID。
          </p>
          <Downloads />
        </div>,
      );
      return;
    }
    waiting(true);
    try {
      const result = await ask('feeds');
      if (!Array.isArray(result.items)) return;
      const items: Thread[] = result.items.map((p: LivePost & { board: string }) => toThread(p, p.board));
      if (!items.length) {
        u.tip('没有读到订阅，请核对订阅 ID');
        return;
      }
      const old = peek().s.follow;
      const fresh = items.filter((t) => !old.includes(t.key));
      registerListing(items);
      edit((s) => {
        const links = { ...s.links },
          lastSeen = { ...s.lastSeen };
        for (const t of items) {
          links[t.key] = t;
          if (!lastSeen[t.key]) lastSeen[t.key] = t.total;
        }
        return { links, lastSeen, follow: [...new Set([...fresh.map((t) => t.key), ...s.follow])] };
      });
      u.tip('读到 ' + items.length + ' 串，新增订阅 ' + fresh.length + ' 串');
    } catch (e) {
      u.tip((e as Error).message);
    } finally {
      waiting(false);
    }
  }
  return (
    <IconButton label="导入 X 岛订阅" disabled={!online || pending} onClick={read}>
      {pending ? <RefreshCw className="spin" size={20} /> : <FolderInput size={21} />}
    </IconButton>
  );
}
export function Follows() {
  const u = useUI(),
    { s, online, checking } = useRun(),
    [tab, pick] = useState('全部');
  const data = s.follow
    .filter((k) => shown(s, k))
    .map((k) => meta(k))
    .filter(
      (t) =>
        t &&
        !s.hidden.includes(t.key) &&
        (tab === '全部' ||
          (tab === '未读' ? s.messages.some((m) => m.key === t.key && !m.read) : !!s.archive[t.key])),
    ) as Thread[];
  return (
    <>
      <Title noBack title="追更">
        {!portable && <ImportSubscriptions />}
        <IconButton
          label="立即检查"
          disabled={checking || !online}
          onClick={() =>
            checkNow()
              .then(u.tip)
              .catch((e) => u.tip(e.message))
          }
        >
          <RefreshCw size={20} className={checking ? 'spin' : ''} />
        </IconButton>
        <IconButton label="提醒设置" onClick={() => u.go({ name: 'reminders' })}>
          <SlidersHorizontal size={21} />
        </IconButton>
        <BellButton />
      </Title>
      <div className="scroll">
        <button className="messageBanner" onClick={() => u.go({ name: 'inbox' })}>
          <i>
            <BellRing size={21} />
          </i>
          <div className="grow">
            <b>消息中心</b>
            <small>{s.messages.filter((m) => shown(s, m.key) && !m.read).length} 串有未读消息</small>
          </div>
          <ChevronRight size={19} />
        </button>
        <button className="configBar" onClick={() => u.go({ name: 'reminders' })}>
          <span className="grow">
            {s.poll.on ? '每 ' + s.poll.minutes + ' 分钟检查' : '自动提醒未开启'} ·{' '}
            {s.poll.all ? '全部订阅' : '提醒名单'} {focusList(s).length}
          </span>
          设置
          <ChevronRight size={14} />
        </button>
        <Pick list={['全部', '未读', '已归档']} value={tab} change={pick} cls="underline" />
        {data.map((t) => (
          <LibraryItem key={t.key} t={t} follow />
        ))}
        {data.length === 0 && (
          <Empty
            title={tab === '未读' ? '消息都读完了' : '这里没有符合条件的串'}
            desc="逛岛时点击星标，即可订阅一条串。"
          />
        )}
        <p className="ending">订阅记录保存在本机{native ? ' · 右上角可导入原站订阅' : ''}</p>
      </div>
    </>
  );
}
export function Inbox() {
  const { s } = useRun(),
    u = useUI();
  return (
    <>
      <Title title="消息中心">
        <button className="tiny blue" onClick={() => markRead()}>
          全部已读
        </button>
        <IconButton label="提醒设置" onClick={() => u.go({ name: 'reminders' })}>
          <Settings2 size={21} />
        </IconButton>
      </Title>
      <div className="scroll">
        {s.messages
          .filter((m) => shown(s, m.key))
          .map((m) => {
            const t = meta(m.key),
              pos = s.position[m.key];
            return (
              <button
                key={m.key}
                className="notice"
                onClick={() => u.open(m.key, undefined, firstUnread(m, t) ?? pos?.n)}
              >
                <i className={m.read ? 'clear' : ''} />
                <div className="grow">
                  <b>{t?.title || 'No.' + liveNo(m.key)}</b>
                  <p>
                    {m.add} 条新回复{m.po > 0 ? ' · PO 更新 ' + m.po + ' 楼' : ''}
                    {m.words ? ' · ' + m.words + ' 字' : ''}
                  </p>
                  <small>
                    {m.read ? '已读' : '未读'} · {liveNo(m.key) ? 'X 岛' : '体验区'} · {ago(m.at)}
                  </small>
                </div>
                <ChevronRight size={17} />
              </button>
            );
          })}
        {!s.messages.some((m) => shown(s, m.key)) && <Empty title="暂无消息" />}
        <p className="note inset">同一条串的更新会合并显示。点击消息可前往这次更新，归档进度单独保留。</p>
      </div>
    </>
  );
}

export function Find() {
  const u = useUI(),
    { s, live, online } = useRun();
  const [q, setQuery] = useState(''),
    [area, setArea] = useState(u.route.facet || (!online ? '本机' : '全部')),
    [po, togglePO] = useState(false),
    [max, more] = useState(30);
  const thread = u.route.key;
  const query = React.useDeferredValue(q.trim());
  const results = useMemo(() => {
    const words =
      query
        .toLowerCase()
        .match(/"[^"]+"|[^\s"]+/g)
        ?.map((t) => t.replace(/"/g, '')) || [];
    if (!words.length) return [];
    const rows: { t: Thread; p: Post }[] = [];
    const keys = thread
      ? [thread]
      : [
          ...new Set([
            ...Object.keys(s.archive),
            ...Object.keys(live),
            ...Object.keys(stock),
            ...s.own.map((t) => t.key),
          ]),
        ];
    for (const key of keys) {
      const t = view(key, area === '本机');
      if (
        !t ||
        (!thread && !shown(s, key)) ||
        s.hidden.includes(key) ||
        (area === '订阅' && !s.follow.includes(key))
      )
        continue;
      for (const p of t.posts) {
        if ((po && !p.po) || s.muted.includes(p.author)) continue;
        const text = (
          (p.n === 1 ? t.title + ' ' + t.board + ' ' + (s.tags[key] || t.tags).join(' ') : '') +
          ' ' +
          p.body +
          ' no.' +
          p.no +
          ' ' +
          p.author
        ).toLowerCase();
        if (words.every((w) => text.includes(w))) rows.push({ t, p });
        if (rows.length > max) return rows;
      }
    }
    return rows;
  }, [
    query,
    s.origin,
    s.archive,
    s.own,
    s.replies,
    s.follow,
    s.hidden,
    s.tags,
    s.muted,
    thread,
    live,
    online,
    area,
    po,
    max,
  ]);
  const hit = query.replace(/"/g, '').split(/\s/)[0];
  const no = query.replace(/^.*?\/t\/|^(?:>>)?(?:No\.)?/i, '').split('?')[0];
  return (
    <>
      <Title title={thread ? '串内搜索' : '全文搜索'} />
      <div className="searchBar">
        <SearchIcon size={18} />
        <input
          autoFocus
          placeholder="关键词、串号或楼号"
          value={q}
          onChange={(e) => {
            setQuery(e.target.value);
            more(30);
          }}
        />
        {q && (
          <IconButton label="清除搜索" onClick={() => setQuery('')}>
            <X size={17} />
          </IconButton>
        )}
      </div>
      <div className="searchOpts">
        {!thread && (
          <Pick
            list={['全部', '本机', '订阅']}
            value={area}
            change={(v) => {
              setArea(v);
              more(30);
            }}
          />
        )}
        <button aria-pressed={po} className={'filter ' + (po ? 'chosen' : '')} onClick={() => togglePO(!po)}>
          只看 PO
        </button>
      </div>
      <div className="scroll">
        {!query ? (
          <div className="formBody">
            <h3>{thread ? '搜索这条串' : '试试搜索'}</h3>
            <div className="tags">
              {(thread
                ? [meta(thread)?.title.slice(0, 3) || '记录', 'PO', '今天']
                : ['海边', '小猫', '旧书店', '守则', '“旅行”']
              ).map((x) => (
                <button key={x} onClick={() => setQuery(x.replace(/[“”]/g, ''))}>
                  {x}
                </button>
              ))}
            </div>
            <p className="note">
              空格分隔多个词，引号内整句查找。范围为已加载和本机保存的楼层。输入 X 岛串号还可以直接打开原串。
            </p>
          </div>
        ) : (
          <>
            {!thread && online && !portable && /^[1-9]\d{2,9}$/.test(no) && Number(no) < 2147483648 && (
              <Row icon={<Globe2 />} label={'打开 X 岛 No.' + no} go={() => u.open('x' + no)} />
            )}
            <div className="subhead">
              匹配 {Math.min(max, results.length)}
              {results.length > max ? '+' : ''} 楼 · 已加载内容
            </div>
            {results.slice(0, max).map(({ t, p }) => {
              const idx = p.body.toLowerCase().indexOf(hit.toLowerCase()),
                start = Math.max(0, idx - 27);
              return (
                <button className="result" key={t.key + p.no} onClick={() => u.open(t.key, p.no, p.n)}>
                  <b>{t.title}</b>
                  <p>
                    {start > 0 ? '…' : null}
                    {idx < 0 ? (
                      p.body.slice(0, 112)
                    ) : (
                      <>
                        {p.body.slice(start, idx)}
                        <mark>{p.body.slice(idx, idx + hit.length)}</mark>
                        {p.body.slice(idx + hit.length, idx + 95)}
                      </>
                    )}
                  </p>
                  <small>
                    {p.n} 楼 · No.{p.no} {p.po ? ' · PO' : ''} ·{' '}
                    {s.archive[t.key]?.posts.some((z) => z.no === p.no) ? '已归档' : describe(t)}
                  </small>
                </button>
              );
            })}
            {!results.length && <Empty title="没有匹配的楼层" desc="试试其他关键词或搜索范围。" />}
            {results.length > max && (
              <button className="moreBtn" onClick={() => more(max + 30)}>
                查看更多
              </button>
            )}
          </>
        )}
      </div>
    </>
  );
}
export function Downloads() {
  return (
    <div className="downloads">
      <p>Android 测试版 · 支持 Android 10 及以上</p>
      {!native && !portable && (
        <>
          <a href="./Bodao-Android.apk" download className="primary wide">
            <Smartphone size={19} />
            下载 Android 测试版
          </a>
          <a href="./bodao-source.zip" download className="option">
            <FileCode2 />
            源码、构建说明与设计稿
            <Download />
          </a>
          <a href="./bodao-offline.html" download className="option">
            <FileDown />
            下载单文件离线体验版
            <Download />
          </a>
          <a href="./design.html" target="_blank" rel="noopener noreferrer" className="option">
            <PanelsIcon />
            查看设计与交互说明
            <ArrowUpRight />
          </a>
        </>
      )}
      <p className="note">
        预览中的体验区使用虚构内容，试发仅在本机可见。Android
        版可在本机导入自己的饼干并使用系统提醒。设备之间不自动同步。
      </p>
      <a href="https://github.com/K-02-b/bodao" target="_blank" rel="noopener noreferrer" className="option">
        <FileCode2 />
        GitHub · K-02-b/bodao
        <ArrowUpRight />
      </a>
      <small>泊岛 0.1.0 · K-02-b · AGPL-3.0</small>
    </div>
  );
}
function PanelsIcon() {
  return <MonitorSmartphone size={20} />;
}
export function Design() {
  return <Downloads />;
}
export function Profile() {
  const u = useUI(),
    { s, online, sim, physical, device } = useRun();
  const drafts = Object.entries(s.drafts).filter(([k, x]) => k.startsWith('body:') && x.trim());
  return (
    <>
      <Title noBack title="我的">
        <IconButton label={s.dark ? '切换浅色' : '切换深色'} onClick={() => edit({ dark: !s.dark })}>
          {s.dark ? <Sun /> : <Moon />}
        </IconButton>
      </Title>
      <div className="scroll profile">
        <button className="profileIntro" onClick={() => u.go({ name: 'cookies' })}>
          <span>
            <Ship size={29} />
          </span>
          <div className="grow">
            <strong>{device.names[device.selected] || '匿名岛民'}</strong>
            <small>
              {device.names.length ? device.names.length + ' 枚本机饼干' : '未导入饼干 · 可匿名浏览'}
            </small>
          </div>
          <ChevronRight size={20} />
        </button>
        <div className="profileStats">
          {[
            ['订阅', s.follow.filter((k) => shown(s, k)).length, 'follow'],
            ['归档', Object.keys(s.archive).filter((k) => shown(s, k)).length, 'archive'],
            ['书签', s.marks.filter((m) => shown(s, m.key)).length, 'archive'],
            ['历史', Object.keys(s.position).filter((k) => shown(s, k)).length, 'archive'],
          ].map(([a, n, to]) => (
            <button
              key={a}
              onClick={() => u.go({ name: to as any, facet: a === '书签' || a === '历史' ? a : undefined })}
            >
              <b>{n}</b>
              {a}
            </button>
          ))}
        </div>
        <div className="group">
          <Row
            icon={<Cookie />}
            label="饼干管理"
            hint="手动导入、二维码、登录获取"
            go={() => u.go({ name: 'cookies' })}
          />
          <Row
            icon={<BellRing />}
            label="消息提醒"
            hint={
              s.poll.on
                ? (s.poll.all ? '全部订阅' : '独立名单') + ' · ' + s.poll.minutes + ' 分钟'
                : '检查间隔、范围和系统通知'
            }
            go={() => u.go({ name: 'reminders' })}
          />
          <Row
            icon={<Mail />}
            label="消息中心"
            go={() => u.go({ name: 'inbox' })}
            tail={<small>{s.messages.filter((m) => shown(s, m.key) && !m.read).length} 未读</small>}
          />
          <Row
            icon={<Pencil />}
            label="草稿箱"
            go={() =>
              u.show(
                '草稿箱',
                drafts.length ? (
                  drafts.map(([k, b]) => {
                    const [, target, ref] = k.split(':'),
                      fresh = target === 'new' || target === 'new-live';
                    return (
                      <Row
                        key={k}
                        label={
                          fresh
                            ? target === 'new-live'
                              ? 'X 岛新串'
                              : '体验区新串'
                            : meta(target)?.title || '回复'
                        }
                        hint={b.slice(0, 36)}
                        icon={<Pencil />}
                        go={() =>
                          u.go({
                            name: 'compose',
                            key: fresh ? undefined : target,
                            from: target === 'new-live' ? 'live' : 'demo',
                            ref: Number(ref) || undefined,
                          })
                        }
                      />
                    );
                  })
                ) : (
                  <Empty title="暂无草稿" />
                ),
              )
            }
            tail={<small>{drafts.length} 条</small>}
          />
        </div>
        <div className="group">
          <Row
            icon={<Globe2 />}
            label="浏览来源"
            go={() => u.show('浏览来源', <Source />)}
            tail={<small>{online ? (s.origin === 'live' ? 'X 岛' : '体验区') : '离线'}</small>}
          />
          <Row
            icon={<WifiOff />}
            label="离线阅读"
            go={() => offline(!sim)}
            disabled={!physical}
            tail={<Switch checked={!online} />}
          />
          <Row icon={<FolderInput />} label="导入归档" go={() => u.show('添加归档', <Importer />)} />
          <Row icon={<Settings2 />} label="阅读与屏蔽设置" go={() => u.go({ name: 'settings' })} />
          <Row
            icon={<CircleHelp />}
            label={native || portable ? '关于泊岛' : '获取应用与设计稿'}
            go={() => u.show('关于泊岛', <Downloads />)}
          />
        </div>
      </div>
    </>
  );
}
