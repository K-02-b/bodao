export const boards = [
  '综合版1',
  '技术宅',
  '规则怪谈',
  '创作茶水间',
  '跑团',
  '文学',
  '游戏综合',
  '数码',
  '宠物',
  '社畜',
];
export const demoBoards = ['时间线', '热榜', '综合版1', '创作', '摄影', '宠物', '美食', '技术宅', '规则怪谈'];
export const native = !!(window as any).Bodao;
export const portable = document.documentElement.hasAttribute('data-portable');
export type Origin = 'demo' | 'live' | 'import' | 'self';
export type Post = {
  no: number;
  n: number;
  author: string;
  time: string;
  body: string;
  po: boolean;
  photo?: string;
  ref?: number;
  page?: number;
};
export type Thread = {
  key: string;
  id: number;
  title: string;
  intro: string;
  board: string;
  author: string;
  time: string;
  origin: Origin;
  total: number;
  photo?: string;
  tags: string[];
  posts: Post[];
  pages?: number;
  loaded?: number[];
  stamp?: number;
};
export type Progress = { no: number; n: number; t: number; offset?: number };
export type Flag = { key: string; no: number; note: string; time: number };
export type Message = {
  key: string;
  latest: number;
  add: number;
  words: number;
  po: number;
  read: boolean;
  at: number;
  total?: number;
};
export type Reminder = {
  on: boolean;
  all: boolean;
  minutes: number;
  list: string[];
  replies: number;
  words: number;
  po: number;
};
export type RecordState = {
  follow: string[];
  archive: Record<string, Thread>;
  position: Record<string, Progress>;
  marks: Flag[];
  poll: Reminder;
  messages: Message[];
  drafts: Record<string, string>;
  tags: Record<string, string[]>;
  own: Thread[];
  replies: Record<string, Post[]>;
  tabs: string[];
  hidden: string[];
  muted: string[];
  dark: boolean;
  font: number;
  line: number;
  noPics: boolean;
  nightDim: boolean;
  lastCheck?: number;
  pin?: string;
  lastSeen: Record<string, number>;
  origin: 'demo' | 'live';
  board: string;
  added: Record<string, number>;
  links: Record<string, Thread>;
};
export const book = 'd0',
  cat = 'd1',
  novel = 'd2';
const base = [
  [
    '创作',
    '在海边开一家旧书店',
    '辞掉工作搬到海边，接手了一间快要关门的旧书店。开个串记录一下每天遇见的人和书。',
    'm0ri7Qx',
    'beach',
    218,
    '5 分钟前',
    '日常 连载 旅行',
  ],
  [
    '宠物',
    '被楼下的橘猫碰瓷了',
    '低头系个鞋带，它就趴在我脚上了。肥肥们，现在怎么办？',
    'pE3a7Ny',
    'cat',
    129,
    '2 分钟前',
    '吸猫 日常',
  ],
  [
    '规则怪谈',
    '夜班便利店员工守则',
    '欢迎加入第 7 号便利店。如果在凌晨三点听到有人敲玻璃，请先确认门外有没有影子。',
    'xK9r2Fq',
    '',
    347,
    '8 分钟前',
    '怪谈 连载',
  ],
  [
    '摄影',
    '交换一张今天的天空吧',
    '坐在去河口湖的车上，云散开的一瞬间。轮到你们了！',
    'K0to8Ua',
    'japan',
    68,
    '12 分钟前',
    '摄影 旅行',
  ],
  [
    '美食',
    '一人食也要好好吃饭',
    '最近迷上了做拉面，从熬汤开始记录下每天的晚饭。欢迎来串里交换菜谱。',
    'su3nA9d',
    'ramen',
    93,
    '25 分钟前',
    '食谱 日常',
  ],
  [
    '综合版1',
    '肥肥们最近在读什么？',
    '下雨天刚好呆在家里翻书。想看看大家的在读书单，不限类型。',
    'E8si0Fy',
    '',
    73,
    '28 分钟前',
    '阅读',
  ],
  [
    '技术宅',
    '用旧手机做了个小小的气象站',
    '接上了温湿度计，让窗边这块屏幕重新亮了。记录一下从选传感器到写小部件的过程。',
    'vKu08Rj',
    'cloud',
    56,
    '39 分钟前',
    '手作 记录',
  ],
  [
    '摄影',
    '一个人的森林旅行',
    '沿着铁轨走到小站，天还没有完全放晴。',
    'rb7aF27',
    'train',
    86,
    '1 小时前',
    '摄影 旅行',
  ],
  [
    '综合版1',
    '今晚的城市像一盘录像带',
    '雨停了之后，招牌的倒影一直延伸到下一条街。',
    '7xK8kTo',
    'city',
    53,
    '2 小时前',
    '日常 摄影',
  ],
  [
    '宠物',
    '小猫长大了',
    '之前在纸箱里捡到的那一小只，已经会站在门口迎接我下班了。',
    'cAtI65v',
    'fluff',
    109,
    '3 小时前',
    '吸猫 记录',
  ],
  [
    '创作',
    '日落之前写完一封信',
    '写给一年后的自己。如果你也想在这里留下一段话，请随意。',
    'XsJyT0c',
    'dusk',
    67,
    '5 小时前',
    '文字 生活',
  ],
] as const;
const replies = [
  '这段写得真好，想知道后面发生了什么。',
  '蹲一个后续，先在这里留个书签。',
  '等了几天终于等到了。',
  '这个角度太有意思了！',
  '看完这一段，我也想起了小时候的夏天。',
  '从第一楼一路追过来了。',
  '好喜欢这段文字里的画面感。',
  '给后面来的肥肥指个路，前面有更新。',
  '昨天睡前又翻了一次前面几页，原来那句话是这个意思。',
  '( ´∀｀) 多来点！',
  '只是路过，结果从头读到了这里。',
  '晚上好，今天过得怎么样？',
  'PO 有空再来聊聊呀。',
  '读到这里突然想喝一杯热茶。',
  '感觉能听到周围的声音了。',
  '今晚也在，留个爪印。',
  '原来还有这种走向！',
  '不知道为什么，有点被安慰到了。',
];
const diary = [
  '开门前在玻璃上贴了一张纸，今天可以拿故事换书。',
  '有个小朋友来找一本关于鲸鱼的书，最后抱着两本绘本坐到了午后。',
  '整理书架的时候，从诗集里掉出来一张去往北方的车票。',
  '岛上下了半天雨。收音机信号不太好，刚好让雨声把空白补上。',
  '把旧桌子搬到了窗前。从这个角度刚好能看见进港的小船。',
  '风把门口的小黑板吹倒了。隔壁花店的姐姐送过来两块鹅卵石。',
  '今天书店打烊得很早，去沙滩捡了一口袋形状奇怪的石头。',
  '新到了一箱旧杂志。有一册的出版时间刚好和我出生在同一天。',
  '店里来了个带着相机的客人，他说是循着一张老照片找到这里的。',
  '有人在留言簿里画了一个小小的月亮。',
];
const ids = [
  'F3o9PkA',
  'nc8tT7u',
  'yX5qW08',
  'Sb48MEz',
  'AXb3k27',
  'p07qr2K',
  'Yu19fEw',
  'cX2i5Lg',
  'aRb5fx0',
  'r72uL0w',
];
const lead: Record<number, Partial<Post>> = {
  184: { body: '之前总听你说起海边的那扇窗，什么时候可以再看看窗外的海呀？', author: 'L7hJ3Np', po: false },
  185: { body: '安静地看了很久，有人也喜欢每天的晚霞吗？', po: false, author: 'S1oAF2c' },
  186: {
    body: '今天提前打烊，去海边走了走。风把书页吹得哗啦响，抬头时整片海都变成了金色。',
    po: true,
    photo: 'beach',
    time: '18:26',
    author: 'm0ri7Qx',
  },
  187: {
    body: '隔着屏幕好像都能闻到海风的味道。这样的日子真好啊。',
    time: '18:32',
    author: 'kT8x3Fd',
    ref: 68612001 + 185,
    po: false,
  },
  188: {
    body: '书店里的那只小猫今天来了吗？上次说给它做的小窝，我一直惦记着。',
    time: '18:39',
    author: 'S1oAF2c',
    po: false,
  },
  189: {
    body: '来了，今天在旅行随笔那一格睡了一下午。',
    time: '18:47',
    author: 'm0ri7Qx',
    po: true,
    ref: 68612001 + 187,
    photo: 'cat',
  },
  207: {
    body: '今天收到一张陌生的明信片。背面是一行小字，说那本在书店买的诗集，已经跟着他走了六个城市。',
    po: true,
    author: 'm0ri7Qx',
    time: '20:51',
  },
  218: { body: '夜里涨潮了，窗边的灯也留给晚归的人。大家明天见。', po: true, author: 'm0ri7Qx', time: '22:06' },
};
export const demos: Thread[] = base.map(([board, title, intro, author, photo, total, time, tags], i) => {
  const id = 68612001 + i * 21000;
  const posts: Post[] = Array.from({ length: total }, (_, j) => {
    const n = j + 1,
      po = !j || (n + i) % 7 === 0;
    let body = !j
      ? intro
      : po
        ? !i
          ? diary[Math.floor(n / 7) % diary.length]
          : [
              '谢谢大家的建议，我把进展继续记在这里。',
              '回来更新啦，大家久等了。',
              '下次会把之前提到的细节也整理出来。',
            ][Math.floor(n / 7) % 3]
        : replies[(j * 7 + i * 5 + Math.floor(j / 15)) % replies.length];
    if (i === 1 && j === 1) body = '这是猫猫的地盘，你已经被收编了。';
    if (i === 1 && j === 2) body = '别动，等它自己醒！记得给我们返图。';
    if (i === 2 && j === 1)
      body = '第一条，夜班只有一个人。如果有穿着红围裙的同事来换班，请把收银台上的时钟拨回十二点。';
    if (i === 2 && j === 2) body = '凌晨三点也要管库存吗……';
    return {
      n,
      no: id + j,
      po: po || (i === 2 && j === 1),
      author: po || (i === 2 && j === 1) ? author : ids[(3 * n + i) % ids.length],
      body,
      photo: j === 0 && photo ? photo : undefined,
      time:
        j === 0
          ? time
          : `${String(9 + (Math.floor(n / 20) % 13)).padStart(2, '0')}:${String((n * 7) % 60).padStart(2, '0')}`,
      ref: j > 1 && j % 8 === 2 ? id + j - 2 : undefined,
      ...(!i ? lead[n] : {}),
    };
  });
  return {
    key: 'd' + i,
    id,
    author,
    board,
    title,
    intro,
    photo: photo || undefined,
    time,
    total,
    posts,
    tags: tags.split(' '),
    origin: 'demo',
  };
});
export const stock: Record<string, Thread> = Object.fromEntries(demos.map((t) => [t.key, t]));
export function initial(): RecordState {
  const now = Date.now();
  const archive: Record<string, Thread> = {},
    position: Record<string, Progress> = {},
    added: Record<string, number> = {};
  for (const [i, n, r] of [
    [0, 206, 186],
    [2, 341, 57],
    [4, 93, 21],
    [7, 86, 12],
    [9, 109, 38],
  ]) {
    const t = demos[i];
    archive[t.key] = { ...t, total: n, posts: t.posts.slice(0, n) };
    position[t.key] = { no: t.id + r - 1, n: r, t: now - (i + 1) * 36e5 };
    added[t.key] = now - i * 42e6;
  }
  return {
    archive,
    position,
    follow: [book, novel, 'd4', 'd7'],
    tabs: [book, novel, 'd4'],
    added,
    links: {},
    marks: [
      { key: book, no: demos[0].id + 185, note: '金色的海面', time: now - 12000 },
      { key: novel, no: demos[2].id + 1, note: '第一条守则', time: now - 8e7 },
    ],
    poll: { on: false, all: true, minutes: 30, list: [book], replies: 1, po: 0, words: 0 },
    messages: [
      { key: book, add: 12, latest: demos[0].id + 217, po: 3, words: 276, read: false, at: now - 300000 },
      { key: novel, add: 6, latest: demos[2].id + 346, po: 1, words: 93, read: false, at: now - 480000 },
    ],
    lastSeen: { [book]: 218, [novel]: 347, d4: 93, d7: 86 },
    drafts: {},
    tags: {},
    own: [],
    replies: {},
    hidden: [],
    muted: [],
    dark: false,
    font: 16,
    line: 1.78,
    noPics: false,
    nightDim: false,
    origin: 'demo',
    board: '时间线',
  };
}
export function describe(t: Thread) {
  return t.origin === 'live'
    ? 'X 岛'
    : t.origin === 'import'
      ? '本地导入'
      : t.origin === 'self'
        ? '本机试发'
        : '体验区';
}
export function toggle(list: string[], key: string) {
  return list.includes(key) ? list.filter((x) => x !== key) : [key, ...list];
}
export function ago(time: number) {
  const min = Math.floor((Date.now() - time) / 60000);
  return min < 1
    ? '刚刚'
    : min < 60
      ? min + ' 分钟前'
      : min < 1440
        ? Math.floor(min / 60) + ' 小时前'
        : Math.floor(min / 1440) + ' 天前';
}
export function localTime(ms: number) {
  return new Date(ms).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false });
}
export function matches(rule: Reminder, info: { add: number; words: number; po: number }) {
  return (
    (rule.replies > 0 && info.add >= rule.replies) ||
    (rule.po > 0 && info.po >= rule.po) ||
    (rule.words > 0 && info.words >= rule.words)
  );
}
export const shown = (s: RecordState, k: string) => s.origin === 'demo' || !/^[ds]\d+$/.test(k);
export const focusList = (s: RecordState) => (s.poll.all ? s.follow : s.poll.list).filter((k) => shown(s, k));
export const liveNo = (key: string) =>
  /^x[1-9]\d{0,9}$/.test(key) && Number(key.substring(1)) <= 2147483647 && key !== 'x9999999'
    ? Number(key.substring(1))
    : 0;
export const livePage = (n: number) => Math.max(1, Math.ceil((n - 1) / 19));
export function viewThread(t: Thread, extra: Post[] = []): Thread {
  return extra.length ? { ...t, total: t.total + extra.length, posts: t.posts.concat(extra) } : t;
}
export function groupMessage(messages: Message[], next: Message): Message[] {
  const old = messages.find((m) => m.key === next.key);
  if (old && old.latest >= next.latest) return messages;
  if (old && !old.read)
    next = { ...next, add: next.add + old.add, words: next.words + old.words, po: next.po + old.po };
  return [next, ...messages.filter((m) => m.key !== next.key)].slice(0, 250);
}
export type LivePost = Omit<Post, 'n'> & { title?: string; replies?: number };
export type LivePage = { op: LivePost; replies: LivePost[]; page: number; pages: number; total?: number };
export function toThread(p: LivePost, board: string): Thread {
  return {
    id: p.no,
    key: 'x' + p.no,
    title: p.title || p.body.replace(/\s/g, ' ').slice(0, 32) || 'No.' + p.no,
    intro: p.body,
    board,
    author: p.author,
    time: p.time,
    origin: 'live',
    total: 1 + (p.replies || 0),
    tags: [],
    posts: [{ ...p, n: 1, page: 1 }],
    pages: Math.max(1, Math.ceil((p.replies || 0) / 19)),
    loaded: [],
  };
}
export function mergePage(prev: Thread | undefined, msg: LivePage, board: string): Thread {
  const t = prev || toThread(msg.op, board);
  if (msg.op.no !== t.id || msg.page < 1 || msg.pages < msg.page) throw Error('页面与当前串不符，已保留旧记录');
  const existing = new Map(t.posts.map((p) => [p.no, p]));
  const { page, op, replies } = msg;
  const incoming = replies.filter((p) => p.no !== op.no && p.no !== 9999999);
  if (incoming.length && page > 1 && !t.loaded?.includes(page) && incoming.every((p) => existing.has(p.no)))
    throw Error('原站返回了重复页，已暂停保存');
  existing.set(op.no, { ...op, n: 1, page: 1 });
  incoming.forEach((p, j) => existing.set(p.no, { ...p, page, n: 2 + 19 * (page - 1) + j }));
  const posts = [...existing.values()].sort((a, b) => a.no - b.no);
  const loaded = [...new Set([...(t.loaded || []), page])].sort((a, b) => a - b);
  const pages = Math.max(t.pages || 1, msg.pages);
  const total = Math.max(msg.total || 0, t.total, posts.length, posts[posts.length - 1]?.n || 0);
  return { ...t, title: op.title || t.title, intro: op.body, posts, loaded, pages, total, stamp: Date.now() };
}
export function firstUnread(m: Message, t?: Thread) {
  const total = m.total || t?.total;
  return total ? Math.max(1, total - m.add + 1) : undefined;
}
export function objectTitle(t: Thread) {
  return 'No.' + t.id + ' · ' + t.title;
}
export function remaining(t: Thread, s: RecordState) {
  const arch = s.archive[t.key];
  return arch ? Math.max(0, t.total - arch.total) : 0;
}
