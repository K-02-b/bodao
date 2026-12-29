import {
  Archive,
  BatteryFull,
  Bell,
  BookOpen,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Compass,
  Download,
  Moon,
  Plus,
  Radio,
  RotateCcw,
  Signal,
  Sun,
  UserRound,
  Wifi,
  WifiOff,
  X,
} from 'lucide-react';
import React, { ReactNode, createContext, useContext, useEffect, useRef, useState } from 'react';
import { book, firstUnread, liveNo, native, shown } from './model';
import { ArchivePage, Boards, Downloads, Find, Follows, Home, Inbox, Profile, Source, Tabs } from './pages';
import { Compose, Reader } from './reading';
import {
  ask,
  base,
  device,
  edit,
  fault,
  markRead,
  meta,
  offline,
  peek,
  remember,
  startListening,
  useRun,
} from './runtime';
import { Cookies, Preferences, Reminders, WaitList } from './settings';

export type Route = {
  name:
    | 'home'
    | 'reader'
    | 'archive'
    | 'follow'
    | 'me'
    | 'inbox'
    | 'search'
    | 'compose'
    | 'reminders'
    | 'list'
    | 'cookies'
    | 'settings';
  key?: string;
  no?: number;
  n?: number;
  ref?: number;
  from?: string;
  facet?: string;
  returnFloor?: number;
  local?: boolean;
  reader?: { n: number; no?: number; offset: number; po: boolean; local: boolean };
};
type Dialog = { title: string; body: ReactNode; tall?: boolean };
type Context = {
  route: Route;
  go: (r: Route) => void;
  back: () => void;
  show: (title: string, body: ReactNode, tall?: boolean) => void;
  close: () => void;
  tip: (text: string) => void;
  open: (key: string, no?: number, n?: number) => void;
  screen: number;
};
const UI = createContext<Context>({} as Context);
export const useUI = () => useContext(UI);
export function IconButton({
  label,
  children,
  className = '',
  ...p
}: React.ButtonHTMLAttributes<HTMLButtonElement> & { label: string }) {
  return (
    <button title={label} aria-label={label} className={'iconBtn ' + className} {...p}>
      {children}
    </button>
  );
}
export function Row({
  icon,
  label,
  hint,
  tail,
  go,
  alert,
  disabled = false,
}: {
  icon: ReactNode;
  label: string;
  hint?: string;
  tail?: ReactNode;
  go?: () => void;
  alert?: boolean;
  disabled?: boolean;
}) {
  return (
    <button className={'option ' + (alert ? 'red' : '')} onClick={go} disabled={disabled}>
      <span className="optionIcon">{icon}</span>
      <span className="grow">
        <b>{label}</b>
        {hint && <small>{hint}</small>}
      </span>
      {tail ?? (go ? <ChevronRight size={17} /> : null)}
    </button>
  );
}
export function Switch({ checked }: { checked: boolean }) {
  return <i className={'switch ' + (checked ? 'yes' : '')} aria-hidden="true" />;
}
export function SwitchRow({
  label,
  checked,
  action,
  hint,
  disabled,
}: {
  label: string;
  checked: boolean;
  action: () => void;
  hint?: string;
  disabled?: boolean;
}) {
  return (
    <button
      className="option"
      role="switch"
      aria-label={label}
      aria-checked={checked}
      onClick={action}
      disabled={disabled}
    >
      <span className="grow">
        <b>{label}</b>
        {hint && <small>{hint}</small>}
      </span>
      <Switch checked={checked} />
    </button>
  );
}
export function Title({
  title,
  children,
  noBack = false,
  hint,
}: {
  title: string;
  children?: ReactNode;
  noBack?: boolean;
  hint?: string;
}) {
  const u = useUI();
  return (
    <header className={'bar ' + (noBack ? 'big' : '')}>
      {!noBack && (
        <IconButton label="返回" onClick={u.back}>
          <ChevronLeft size={25} />
        </IconButton>
      )}
      <div className="grow">
        <h1>{title}</h1>
        {hint && <small>{hint}</small>}
      </div>
      {children}
    </header>
  );
}
export function Empty({
  title,
  desc,
  children,
  icon = <BookOpen />,
}: {
  title: string;
  desc?: string;
  children?: ReactNode;
  icon?: ReactNode;
}) {
  return (
    <div className="empty">
      <i>{icon}</i>
      <h3>{title}</h3>
      {desc && <p>{desc}</p>}
      {children}
    </div>
  );
}
export function Pick({
  list,
  value,
  change,
  cls = '',
}: {
  list: string[];
  value: string;
  change: (v: string) => void;
  cls?: string;
}) {
  return (
    <div className={'pick ' + cls}>
      {list.map((x) => (
        <button key={x} aria-pressed={x === value} onClick={() => change(x)}>
          {x}
        </button>
      ))}
    </div>
  );
}
export function Photo({ id, alt = '串内配图', cls = '' }: { id?: string; alt?: string; cls?: string }) {
  const url = (window as any).assets?.[id || ''] || './media/' + (id || '') + '.jpg';
  return id ? <img src={url} alt={alt} className={cls} decoding="async" /> : null;
}
export function Brand() {
  return (
    <span className="brand">
      <svg aria-hidden="true" viewBox="0 0 40 40">
        <circle cx="30.5" cy="9.5" r="5.2" fill="#FF9852" />
        <path d="M18.7 3 4 25q8-3 15 .5ZM22.1 10v15L36 22Z" fill="currentColor" />
        <path
          d="M1 28c8-5 15 4 26 0l11-4c-3.8 10-10.5 9.8-17.4 9.2C13.2 32.6 9 29.5 5 31Z"
          fill="currentColor"
        />
        <path
          d="M5.5 36q6-3.2 13.8-1t13.3-.3"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
        />
      </svg>
      <b>泊岛</b>
    </span>
  );
}
export function TabsButton() {
  const { s } = useRun(),
    u = useUI();
  return (
    <IconButton label="打开标签页" onClick={() => u.show('标签页', <Tabs />, true)}>
      <span className="tabnum">{s.tabs.filter((k) => shown(s, k)).length}</span>
    </IconButton>
  );
}
export function BellButton() {
  const { s } = useRun(),
    u = useUI();
  return (
    <IconButton label="消息中心" onClick={() => u.go({ name: 'inbox' })}>
      <Bell size={22} />
      {s.messages.some((m) => shown(s, m.key) && !m.read) && <i className="dot" />}
    </IconButton>
  );
}
export function SourceBtn() {
  const { s, online } = useRun(),
    u = useUI();
  return (
    <button className={'sourceBtn ' + (!online ? 'off' : '')} onClick={() => u.show('浏览来源', <Source />)}>
      <i />
      {online ? (s.origin === 'demo' ? '体验区' : 'X 岛在线') : '本机'}
      <ChevronDown size={13} />
    </button>
  );
}
function Nav({ name }: { name: string }) {
  const u = useUI(),
    { s } = useRun();
  return (
    <nav className="tabbar">
      {(
        [
          ['home', Compass, name === 'home' ? '选版 ▾' : '逛岛'],
          ['follow', Radio, '追更'],
          ['compose', Plus, '发串'],
          ['archive', Archive, '归档'],
          ['me', UserRound, '我的'],
        ] as const
      ).map(([key, Icon, label]) => (
        <button
          key={key}
          onClick={() => key === 'home' && name === key ? u.show('选择版块', <Boards />, true) : u.go({ name: key })}
          aria-label={label}
          className={key === 'compose' ? 'plus' : key === name ? 'current' : ''}
        >
          {key === 'compose' ? (
            <span>
              <Plus size={26} strokeWidth={2.2} />
            </span>
          ) : (
            <>
              <i>
                <Icon size={23} strokeWidth={name === key ? 2.35 : 1.9} />
                {key === 'follow' && s.messages.some((m) => shown(s, m.key) && !m.read) && (
                  <em className="dot" />
                )}
              </i>
              {label}
            </>
          )}
        </button>
      ))}
    </nav>
  );
}
const roots = ['home', 'archive', 'follow', 'me'];
export function Device({ first, screen }: { first: Route; screen: number }) {
  const [hist, stack] = useState<Route[]>(roots.includes(first.name) ? [first] : [{ name: 'home' }, first]);
  const r = hist.at(-1)!;
  const [dialog, setDialog] = useState<Dialog | null>(null);
  const [toast, setToast] = useState(''),
    timer = useRef(0),
    [stamp, setStamp] = useState(0);
  const { s, physical, online } = useRun();
  const close = () => setDialog(null);
  const tip = (x: string) => {
    window.clearTimeout(timer.current);
    setToast(x);
    timer.current = window.setTimeout(() => setToast(''), 2800);
  };
  const go = (route: Route) => {
    close();
    if (roots.includes(route.name)) stack([route]);
    else stack((prev) => [...prev.slice(-12), route]);
    setStamp((x) => x + 1);
  };
  const back = () => {
    if (dialog) close();
    else if (hist.length > 1) {
      stack((p) => p.slice(0, -1));
      setStamp((x) => x + 1);
    } else if (r.name !== 'home') go({ name: 'home' });
    else if (native) void ask('background');
  };
  const open = (key: string, no?: number, n?: number) => {
    const t = meta(key);
    if (t) remember(t);
    if (!base(key) && !peek().online) {
      tip('本机尚未保存这条串，联网后再打开');
      return;
    }
    if (liveNo(key) || peek().s.messages.some((m) => m.key === key && !m.read)) markRead(key);
    edit((s) => ({ tabs: [key, ...s.tabs.filter((k) => k !== key)].slice(0, 15) }));
    go({ name: 'reader', key, no, n });
  };
  const context: Context = {
    go,
    back,
    route: r,
    show: (title, body, tall) => setDialog({ title, body, tall }),
    close,
    open,
    tip,
    screen,
  };
  const ref = useRef(context);
  ref.current = context;
  // One browser history entry while inside the app. At home Back exits normally.
  const nested = !!dialog || hist.length > 1 || r.name !== 'home';
  useEffect(() => {
    if (screen !== 0 || native) return;
    const onBack = () => {
      if (!nested) return;
      ref.current.back();
      if (dialog ? hist.length > 1 || r.name !== 'home' : hist.length > 2 || (hist.length === 2 && hist[0].name !== 'home')) {
        history.pushState({ bodao: true }, '');
      }
    };
    if (nested && !history.state?.bodao) history.pushState({ bodao: true }, '');
    else if (!nested && history.state?.bodao) history.back();
    window.addEventListener('popstate', onBack);
    return () => window.removeEventListener('popstate', onBack);
  }, [screen, nested, dialog, hist]);
  const prevFocus = useRef<HTMLElement | null>(null);
  useEffect(() => {
    const handler = (e: KeyboardEvent) => {
      if (
        e.key === 'Escape' &&
        (screen === 0 ||
          document.activeElement?.closest('.device')?.getAttribute('data-screen') === String(screen))
      ) {
        if (
          screen === 0 &&
          document.activeElement?.closest('.device')?.getAttribute('data-screen') &&
          document.activeElement?.closest('.device')?.getAttribute('data-screen') !== '0'
        )
          return;
        ref.current.back();
      }
    };
    window.addEventListener('keydown', handler);
    return () => window.removeEventListener('keydown', handler);
  }, []);
  useEffect(() => {
    if (screen !== 0) return;
    return startListening((m) => {
      if (m === 'back') ref.current.back();
      else if (m.startsWith('!')) ref.current.tip(m.slice(1));
      else if (liveNo(m))
        void device().then(() => {
          const notice = peek().s.messages.find((item) => item.key === m && !item.read);
          ref.current.open(m, undefined, notice ? firstUnread(notice, meta(m)) : undefined);
        });
      else if (m === 'resume') void device();
    });
  }, [screen]);
  useEffect(() => {
    if (!dialog) return;
    const active = document.activeElement as HTMLElement;
    prevFocus.current = active;
    return () => {
      if (active?.isConnected) active.focus({ preventScroll: true });
    };
  }, [!!dialog]);
  const panes: Record<string, ReactNode> = {
    home: <Home />,
    reader: <Reader />,
    archive: <ArchivePage />,
    follow: <Follows />,
    inbox: <Inbox />,
    me: <Profile />,
    search: <Find />,
    compose: <Compose />,
    reminders: <Reminders />,
    list: <WaitList />,
    cookies: <Cookies />,
    settings: <Preferences />,
  };
  const drag = useRef(0);
  return (
    <UI.Provider value={context}>
      <section
        className={'device ' + (s.nightDim ? 'dim' : '')}
        data-screen={screen}
        aria-label={['浏览窗口', '阅读窗口', '归档窗口'][screen]}
      >
        <div className="glass">
          <div className="sys" aria-hidden="true">
            <strong>9:41</strong>
            <i />
            <span>
              <Signal size={15} strokeWidth={3} />
              <Wifi size={15} strokeWidth={2.7} />
              <BatteryFull size={20} />
            </span>
          </div>
          <div className="screen">
            {!online && r.name !== 'reader' && (
              <button
                className="offStrip"
                onClick={() => (physical ? offline(false) : tip('请检查手机的网络连接'))}
              >
                <WifiOff size={14} /> {physical ? '模拟离线 · 点此恢复网络' : '网络不可用 · 仅显示本机内容'}
              </button>
            )}
            <div className={'pane ' + r.name} data-page={r.name} key={stamp}>
              {panes[r.name]}
            </div>
            {roots.includes(r.name) && <Nav name={r.name} />}
            {dialog && (
              <div
                className="overlay"
                onMouseDown={(e) => {
                  if (e.currentTarget === e.target) close();
                }}
              >
                <section
                  role="dialog"
                  aria-modal="true"
                  aria-label={dialog.title}
                  key={dialog.title}
                  className={'sheet ' + (dialog.tall ? 'tall' : '')}
                >
                  <div
                    className="sheetTitle"
                    onTouchStart={(e) => (drag.current = e.touches[0].clientY)}
                    onTouchEnd={(e) => {
                      if (e.changedTouches[0].clientY - drag.current > 55) close();
                    }}
                  >
                    <i />
                    <h2>{dialog.title}</h2>
                    <IconButton label="关闭" onClick={close}>
                      <X size={19} />
                    </IconButton>
                  </div>
                  <div className="sheetInner">{dialog.body}</div>
                </section>
              </div>
            )}
            {toast && (
              <div className="toast" role="status">
                {toast}
              </div>
            )}
          </div>
          <div className="homeLine" aria-hidden="true">
            <i />
          </div>
        </div>
      </section>
    </UI.Provider>
  );
}
export function App() {
  const { s, physical, online, ready, fault: warn } = useRun();
  const [width, setWidth] = useState(innerWidth),
    [height, setHeight] = useState(innerHeight);
  const [reset, restart] = useState(0),
    [info, about] = useState('');
  const wide = !native && width >= 720 && !matchMedia('(pointer: coarse) and (max-height: 600px)').matches;
  const count = width >= 1080 ? 3 : width >= 720 ? 2 : 1;
  const scale = wide ? Math.min((width - 68 - (count - 1) * 28) / (count * 402), (height - 126) / 838, 1.1) : 1;
  useEffect(() => {
    let fn = () => {
      setWidth(innerWidth);
      setHeight(innerHeight);
    };
    addEventListener('resize', fn);
    return () => removeEventListener('resize', fn);
  }, []);
  useEffect(() => {
    document.documentElement.dataset.theme = s.dark ? 'dark' : 'light';
    document.querySelector('meta[name=theme-color]')?.setAttribute('content', s.dark ? '#141b27' : '#ffffff');
  }, [s.dark]);
  if (!ready)
    return (
      <div className="boot">
        <Brand />
      </div>
    );
  return (
    <div
      className={wide ? 'demo' : 'mobile'}
      style={{ '--zoom': Math.max(0.64, scale) } as React.CSSProperties}
    >
      {wide && (
        <header className="top">
          <Brand />
          <i />
          <b>移动端体验</b>
          <div className="spacer" />
          <button onClick={() => offline(online)} className={!online ? 'isOffline' : ''} disabled={!physical}>
            {online ? <Wifi /> : <WifiOff />}
            {online ? '模拟断网' : physical ? '恢复联网' : '已离线'}
          </button>
          <button onClick={() => edit({ dark: !s.dark })}>
            {s.dark ? <Sun /> : <Moon />}
            {s.dark ? '浅色' : '深色'}
          </button>
          <button onClick={() => restart((x) => x + 1)}>
            <RotateCcw />
            复位视图
          </button>
          <button className="primary" onClick={() => about('获取应用')}>
            <Download />
            获取应用
          </button>
        </header>
      )}
      <div className="stage" key={reset}>
        <Device first={{ name: 'home' }} screen={0} />
        {wide && <Device screen={1} first={{ name: 'reader', key: book }} />}
        {wide && count === 3 && <Device screen={2} first={{ name: 'archive' }} />}
      </div>
      {warn && (
        <button className="fault" onClick={() => fault('')}>
          {warn} ×
        </button>
      )}
      {info && (
        <div
          className="outside"
          role="dialog"
          aria-label={info}
          onClick={(e) => {
            if (e.target === e.currentTarget) about('');
          }}
        >
          <div className="package">
            <div className="row">
              <Brand />
              <span className="grow" />
              <IconButton label="关闭" onClick={() => about('')}>
                <X />
              </IconButton>
            </div>
            <Downloads />
          </div>
        </div>
      )}
    </div>
  );
}
