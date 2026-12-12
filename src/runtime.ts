import { useSyncExternalStore } from 'react';
import {
  type LivePage,
  type LivePost,
  type Message,
  type RecordState,
  type Thread,
  focusList,
  groupMessage,
  initial,
  liveNo,
  matches,
  mergePage,
  native,
  portable,
  stock,
  toggle,
  viewThread,
} from './model';

export type Device = {
  names: string[];
  selected: number;
  allowed: boolean;
  channels?: Record<string, boolean>;
  scheduled?: boolean;
  check?: number;
  checking?: boolean;
  failures?: number;
  remaining?: number;
};
type View = {
  s: RecordState;
  online: boolean;
  physical: boolean;
  live: Record<string, Thread>;
  device: Device;
  sim: boolean;
  ready: boolean;
  fault: string;
  busy: Record<string, string>;
  checking: boolean;
  progress: number;
};
let state: View = {
  s: initial(),
  online: navigator.onLine,
  physical: navigator.onLine,
  live: {},
  device: { names: [], selected: -1, allowed: false },
  sim: false,
  ready: false,
  fault: '',
  busy: {},
  checking: false,
  progress: 0,
};
const listeners = new Set<() => void>();
const subscribe = (f: () => void) => {
  listeners.add(f);
  return () => {
    listeners.delete(f);
  };
};
export function useRun() {
  return useSyncExternalStore(subscribe, () => state);
}
export function peek() {
  return state;
}
function replace(p: Partial<View>) {
  state = { ...state, ...p };
  listeners.forEach((f) => f());
}
export function fault(m: string) {
  replace({ fault: m });
}
let database: IDBDatabase | undefined;
let saved: Record<string, Thread> = {};
let saveId = 0;
export function persist() {
  clearTimeout(saveId);
  if (!database) return;
  try {
    const { archive, ...prefs } = state.s;
    const tx = database.transaction('records', 'readwrite'),
      store = tx.objectStore('records');
    for (const k of Object.keys(saved)) if (!archive[k]) store.delete('archive:' + k);
    for (const [k, v] of Object.entries(archive)) if (saved[k] !== v) store.put(v, 'archive:' + k);
    store.put({ ...prefs, ids: Object.keys(archive) }, 'prefs');
    saved = archive;
    tx.onabort = () => {
      saved = {};
      fault('存储空间不足，本次变更未保存，请导出备份。');
    };
  } catch {
    fault('本机写入失败，请检查存储权限。');
  }
}
export function edit(p: Partial<RecordState> | ((s: RecordState) => Partial<RecordState>), fast = false) {
  const old = state.s,
    delta = typeof p === 'function' ? p(old) : p;
  replace({ s: { ...old, ...delta } });
  if (!state.ready) return;
  if (fast) {
    clearTimeout(saveId);
    saveId = window.setTimeout(persist, 200);
  } else persist();
  if (native && ('poll' in delta || 'follow' in delta || 'links' in delta)) syncNative();
}
const callbacks = new Map<number, (data: any) => void>();
let sequence = 0;
export function ask(cmd: string, data: any = {}): Promise<any> {
  if (!native) return Promise.reject(Error('请在安卓版中使用'));
  return new Promise((resolve, reject) => {
    const id = ++sequence;
    callbacks.set(id, (result) => (result.error ? reject(Error(result.error)) : resolve(result)));
    try {
      (window as any).Bodao.send(JSON.stringify({ id, cmd, data }));
    } catch {
      callbacks.delete(id);
      reject(Error('设备暂不可用'));
    }
  });
}
let events: { cmd: string; data: any }[] = [];
export function takeEvents() {
  const e = events;
  events = [];
  return e;
}
(window as any).onBodao = (msg: any) => {
  if (msg.id) {
    const cb = callbacks.get(msg.id);
    callbacks.delete(msg.id);
    cb?.(msg.data);
    return;
  }
  if (msg.cmd === 'device') {
    replace({ device: msg.data });
    return;
  }
  if (msg.cmd === 'notices') {
    ingestNative(msg.data);
    return;
  }
  if (msg.cmd === 'net') {
    physical(!!msg.data.value);
    return;
  }
  if (msg.cmd === 'open' || msg.cmd === 'back' || msg.cmd === 'message' || msg.cmd === 'resume') {
    events.push(msg);
    window.dispatchEvent(new Event('bodao-event'));
  }
};
export async function device() {
  if (!native) return;
  try {
    replace({ device: await ask('status') });
    ingestNative(await ask('notices'));
  } catch {
    fault('暂未能刷新设备状态');
  }
}
function ingestNative(a: Message[]) {
  if (!Array.isArray(a) || !a.length) return;
  let messages = state.s.messages,
    links = state.s.links;
  for (const item of [...a].sort((a, b) => a.at - b.at)) {
    const old = messages.find((m) => m.key === item.key);
    if (old && (old.latest > item.latest || (old.latest === item.latest && (old.read || !item.read)))) continue;
    messages = [item, ...messages.filter((m) => m.key !== item.key)].slice(0, 250);
    if ((!old || old.latest < item.latest) && links[item.key])
      links = {
        ...links,
        [item.key]: {
          ...links[item.key],
          total: Math.max(links[item.key].total, item.total || (state.s.lastSeen[item.key] || 0) + item.add),
        },
      };
  }
  if (messages !== state.s.messages) edit({ messages, links });
}
function syncNative() {
  const { s } = state;
  const refs = [...new Set([...s.follow, ...s.poll.list])].filter(liveNo).map((key) => {
    const t = base(key);
    return {
      id: liveNo(key),
      total: t?.total || s.lastSeen[key] || 0,
      latest: t?.loaded?.includes(t.pages || 1) ? t.posts.at(-1)?.no : 0,
    };
  });
  const req = {
    ...s.poll,
    on: s.poll.on && !state.sim,
    follow: s.follow.map(liveNo).filter(Boolean),
    list: s.poll.list.map(liveNo).filter(Boolean),
    refs,
  };
  void ask('configure', req)
    .then((r) => replace({ device: r }))
    .catch(() => fault('系统未接受后台检查配置，请检查通知设置'));
}
export function markRead(key?: string) {
  edit((s) => ({ messages: s.messages.map((m) => (!key || m.key === key ? { ...m, read: true } : m)) }));
  if (native) void ask('read', { key: key || '' }).catch(() => {});
}
function physical(on: boolean) {
  replace({ physical: on, online: on && !state.sim });
}
export function offline(sim: boolean) {
  replace({ sim, online: state.physical && !sim });
  if (native) syncNative();
}
export function base(key: string, local = false): Thread | undefined {
  const { s, live, online } = state;
  if (local || !online) return s.archive[key] || s.own.find((t) => t.key === key);
  return live[key] || stock[key] || s.own.find((t) => t.key === key) || s.archive[key] || s.links[key];
}
export function meta(key: string): Thread | undefined {
  return base(key) || state.s.links[key] || stock[key] || state.live[key];
}
export function view(key: string, local = false) {
  const t = base(key, local);
  return t ? viewThread(t, state.s.replies[key]) : undefined;
}
export function remember(t: Thread) {
  if (t.origin !== 'live') return;
  edit((s) => ({ links: { ...s.links, [t.key]: { ...t, posts: [t.posts[0]], loaded: [] } } }));
}
export function subscribeKey(k: string) {
  const t = meta(k);
  if (!t) return;
  remember(t);
  edit((s) => ({ follow: toggle(s.follow, k), lastSeen: { ...s.lastSeen, [k]: t.total } }));
}
export function notifyKey(k: string) {
  const t = meta(k);
  if (!t) return;
  remember(t);
  edit((s) => ({
    poll: { ...s.poll, list: toggle(s.poll.list, k) },
    lastSeen: { ...s.lastSeen, [k]: s.lastSeen[k] || t.total },
  }));
}
export function registerListing(threads: Thread[]) {
  const live = { ...state.live };
  for (const t of threads) {
    const prev = live[t.key] || state.s.archive[t.key];
    live[t.key] = prev
      ? {
          ...t,
          posts: prev.posts,
          loaded: prev.loaded,
          pages: Math.max(t.pages || 1, prev.pages || 1),
          total: Math.max(prev.total, t.total),
        }
      : t;
  }
  replace({ live });
}
export async function getJSON<T>(path: string): Promise<T> {
  if (!state.online) throw Error('当前离线，可阅读已归档的内容');
  if (portable) throw Error('离线包不含网络接口，请在在线预览或安卓版中浏览 X 岛');
  const signal = new AbortController();
  const timer = setTimeout(() => signal.abort(), 25000);
  try {
    const resp = await fetch('/read/' + path, {
      signal: signal.signal,
      credentials: 'omit',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
    });
    const data = await resp.json();
    if (!resp.ok || data.error) throw Error(data.error || '没有读到公开页面');
    return data as T;
  } catch (e) {
    throw e instanceof TypeError || e instanceof DOMException ? Error('网络连接失败，请稍后重试') : e;
  } finally {
    clearTimeout(timer);
  }
}
export const readBoard = (name: string, page: number) =>
  getJSON<{ items: LivePost[] }>('board?name=' + encodeURIComponent(name) + '&page=' + page);
const inflight = new Map<string, Promise<Thread>>();
export async function loadPage(k: string, page = 1, saveViewed = true, newBoard = 'X 岛') {
  const id = liveNo(k);
  if (!id) throw Error('请输入有效的 X 岛串号');
  const token = k + '-' + page;
  if (!inflight.has(token)) {
    const job = getJSON<LivePage>('thread?no=' + id + '&page=' + page)
      .then((data) => {
        if (data.op.no !== id || data.page !== page) throw Error('原站返回的串号或页码不符');
        const prev = state.live[k] || state.s.archive[k] || state.s.links[k];
        const t = mergePage(prev, data, prev?.board || newBoard);
        replace({ live: { ...state.live, [k]: t } });
        if (saveViewed && state.s.archive[k]) snapshot(t);
        return t;
      })
      .finally(() => inflight.delete(token));
    inflight.set(token, job);
  }
  return inflight.get(token)!;
}
export function snapshot(t: Thread) {
  edit((s) => ({ archive: { ...s.archive, [t.key]: t }, added: { ...s.added, [t.key]: Date.now() } }));
}
export function removeLocal(k: string) {
  cancel(k);
  edit((s) => {
    const archive = { ...s.archive };
    delete archive[k];
    return { archive };
  });
}
const active = new Map<string, AbortController>();
export function cancel(key: string) {
  active.get(key)?.abort();
}
export async function saveLocal(
  key: string,
  full = false,
  onProgress?: (msg: string) => void,
): Promise<string> {
  if (active.has(key)) return '正在归档，可在归档页暂停';
  let t = base(key);
  if (!t) throw Error('本机还没有这条串，请先联网');
  if (t.origin !== 'live') {
    snapshot(t);
    return '已归档 · ' + t.posts.length + ' 楼可离线读';
  }
  if (!state.online) throw Error('已离线，连接网络后可以继续保存');
  const job = new AbortController();
  active.set(key, job);
  const progress = (m: string) => {
    onProgress?.(m);
    replace({ busy: { ...state.busy, [key]: m } });
  };
  try {
    const earlier = state.s.archive[key];
    const last = earlier?.loaded?.at(-1);
    if (!t.loaded?.length || earlier) {
      progress(last ? '正在核对末页' : '正在保存首屏');
      t = await loadPage(key, last || 1, false);
    }
    if (job.signal.aborted) return '已暂停';
    snapshot(t);
    if (full) {
      const done = new Set(t.loaded || []);
      for (let i = 1; i <= (t.pages || 1); i++) {
        if (done.has(i)) continue;
        if (!state.online || job.signal.aborted) break;
        progress('正在归档 ' + i + ' / ' + t.pages + ' 页');
        t = await loadPage(key, i, false);
        if (!state.online || job.signal.aborted) break;
        done.add(i);
        snapshot(t);
      }
    }
    return job.signal.aborted || !state.online
      ? '已暂停，已存页面保留'
      : '本机已存 ' + (t.loaded?.length || 0) + ' / ' + (t.pages || 1) + ' 页';
  } finally {
    active.delete(key);
    const busy = { ...state.busy };
    delete busy[key];
    replace({ busy });
  }
}
export function startListening(cb: (m: string) => void) {
  const update = () => {
    for (const e of takeEvents())
      cb(e.cmd === 'open' ? String(e.data.key) : e.cmd === 'message' ? '!' + e.data.text : e.cmd);
  };
  window.addEventListener('bodao-event', update);
  update();
  return () => window.removeEventListener('bodao-event', update);
}

export async function checkNow(manual = true) {
  if (state.checking || state.device.checking) return '正在检查更新';
  const selected = focusList(state.s);
  if (!selected.length) return state.s.poll.all ? '还没有订阅的串' : '提醒名单为空，请先选串';
  if (!state.online) return '当前离线，不发出请求';
  replace({ checking: true });
  try {
    const live = selected.filter(liveNo);
    let fails = 0,
      total = 0,
      checked = live.length,
      left = 0;
    if (native && live.length) {
      const answer = await ask('check', { manual });
      await device();
      if (answer.busy) return '后台正在检查';
      fails = answer.failures || 0;
      total += answer.changed || 0;
      checked = answer.checked ?? checked;
      left = answer.remaining || 0;
    } else {
      for (const k of live) {
        if (!state.online || !focusList(state.s).includes(k)) break;
        try {
          const last = state.s.lastSeen[k] ?? meta(k)?.total ?? 0;
          let t = await loadPage(k, 1, false);
          if ((t.pages || 1) > 1) t = await loadPage(k, t.pages!, false);
          const diff = t.total - last;
          if (last > 0 && diff > 0) {
            const added = t.posts.filter((p) => p.n > last);
            const message: Message = {
              key: k,
              total: t.total,
              add: diff,
              latest: t.posts.at(-1)!.no,
              po: added.filter((p) => p.po).length,
              words: added.reduce((n, p) => n + p.body.replace(/\s/g, '').length, 0),
              at: Date.now(),
              read: false,
            };
            if (matches(state.s.poll, message)) {
              total++;
              edit((s) => ({
                messages: groupMessage(s.messages, message),
                lastSeen: { ...s.lastSeen, [k]: t.total },
              }));
            }
          } else if (!last) edit((s) => ({ lastSeen: { ...s.lastSeen, [k]: t.total } }));
          remember(t);
        } catch {
          fails++;
        }
      }
    }
    edit({ lastCheck: Date.now() });
    const demo = selected.filter(
      (k) => !liveNo(k) && state.s.messages.some((m) => m.key === k && !m.read),
    ).length;
    return (
      (live.length
        ? '检查了 ' +
          checked +
          ' 条在线串，' +
          total +
          ' 条更新' +
          (left ? '，余 ' + left + ' 条下次继续' : '') +
          (fails ? '，' + fails + ' 条未能读取' : '')
        : '') +
      (demo ? (live.length ? ' · ' : '') + demo + ' 条示例串未读' : !live.length ? '示例串已读完' : '')
    );
  } finally {
    replace({ checking: false });
  }
}
export async function init() {
  try {
    const db = await new Promise<IDBDatabase>((yes, no) => {
      const req = indexedDB.open('bodao-mobile-v1', 1);
      req.onupgradeneeded = () => req.result.createObjectStore('records');
      req.onsuccess = () => yes(req.result);
      req.onerror = () => no(req.error);
      req.onblocked = () => no(Error());
    });
    database = db;
    const cfg = await new Promise<any>((yes, no) => {
      const req = db.transaction('records').objectStore('records').get('prefs');
      req.onsuccess = () => yes(req.result);
      req.onerror = () => no(req.error);
    });
    if (cfg) {
      const archive: Record<string, Thread> = {};
      const tx = db.transaction('records').objectStore('records');
      await Promise.all(
        (cfg.ids as string[]).map(
          (k) =>
            new Promise<void>((ok, no) => {
              const q = tx.get('archive:' + k);
              q.onsuccess = () => {
                if (q.result) archive[k] = q.result;
                ok();
              };
              q.onerror = () => no(q.error);
            }),
        ),
      );
      delete cfg.ids;
      saved = archive;
      replace({ s: { ...initial(), ...cfg, archive } });
    } else persist();
  } catch {
    database = undefined;
    fault('浏览器不支持本机存储，关闭前请先导出。');
  }
  window.addEventListener('online', () => physical(true));
  window.addEventListener('offline', () => physical(false));
  window.addEventListener('pagehide', persist);
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) persist();
    else void device();
  });
  replace({ ready: true });
  if (native) {
    await device();
    syncNative();
    void ask('ready').catch(() => {});
  }
  let start = Date.now();
  setInterval(() => {
    const { s, online, device: d } = state;
    if (!document.hidden && native && d.checking && !state.checking) void device();
    if (
      !document.hidden &&
      s.poll.on &&
      online &&
      Date.now() - Math.max(start, s.lastCheck || 0, d.check || 0) >= s.poll.minutes * 60e3
    ) {
      start = Date.now();
      void checkNow(false).catch(() => {});
    }
  }, 15000);
}
