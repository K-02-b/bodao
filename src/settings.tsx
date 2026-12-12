import {
  AlarmClock,
  Bell,
  BellPlus,
  BellRing,
  Check,
  ChevronRight,
  Clipboard,
  Cookie,
  Globe,
  KeyRound,
  Mail,
  QrCode,
  RefreshCw,
  ShieldCheck,
  SlidersHorizontal,
  Smartphone,
  Trash2,
  UserRound,
  X,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { describe, focusList, liveNo, localTime, native, portable, Reminder, shown, stock } from './model';
import { Downloads } from './pages';
import { ask, checkNow, device, edit, loadPage, meta, notifyKey, remember, useRun } from './runtime';
import { IconButton, Row, SwitchRow, Title, useUI } from './ui';
function update(delta: Partial<Reminder>) {
  edit((s) => ({ poll: { ...s.poll, ...delta } }));
}
function Interval() {
  const u = useUI(),
    { s } = useRun();
  const [value, v] = useState(String(s.poll.minutes));
  const n = Number(value),
    valid = Number.isInteger(n) && n > 0 && n <= 1440;
  return (
    <div className="formBody">
      <div className="choices intervals">
        {[5, 15, 30, 60, 180, 360].map((a) => (
          <button key={a} className={n === a ? 'chosen' : ''} onClick={() => v(String(a))}>
            {a < 60 ? a + ' 分钟' : a / 60 + ' 小时'}
          </button>
        ))}
      </div>
      <label>
        自定义间隔（分钟）
        <input
          type="number"
          min="1"
          max="1440"
          inputMode="numeric"
          value={value}
          onChange={(e) => v(e.target.value)}
        />
      </label>
      <p className="note">
        {valid
          ? '应用打开时每 ' +
            n +
            ' 分钟检查，Android 后台至少间隔 ' +
            Math.max(n, 15) +
            ' 分钟。省电模式可能推迟执行。'
          : '请输入 1 到 1440 之间的整数。'}
      </p>
      <button
        className="primary wide"
        disabled={!valid}
        onClick={() => {
          update({ minutes: n });
          u.close();
          u.tip('检查间隔已保存');
        }}
      >
        保存间隔
      </button>
    </div>
  );
}
function Criteria() {
  const { s } = useRun(),
    u = useUI();
  const [val, v] = useState({ replies: s.poll.replies, po: s.poll.po, words: s.poll.words });
  const valid =
    Object.values(val).some((n) => n > 0) &&
    Object.values(val).every((n) => Number.isInteger(n) && n >= 0 && n <= 999999);
  return (
    <div className="formBody">
      <p className="note">任一条件满足时提醒一次。填 0 表示禁用该条件。未达到的更新会保留到下次检查。</p>
      {(
        [
          ['replies', '新增回复数', '楼'],
          ['po', 'PO 新增回复', '楼'],
          ['words', '新增正文字数', '字'],
        ] as const
      ).map(([k, title, unit]) => (
        <label className="numeric" key={k}>
          <span className="grow">{title}</span>
          <input
            type="number"
            inputMode="numeric"
            value={val[k] || ''}
            placeholder="0"
            onChange={(e) => v({ ...val, [k]: Number(e.target.value) })}
          />
          {unit}
        </label>
      ))}
      {!valid && <p className="note">至少设置一个正整数。最大值为 999999。</p>}
      <button
        className="primary wide"
        disabled={!valid}
        onClick={() => {
          update(val);
          u.close();
          u.tip('提醒条件已保存');
        }}
      >
        保存条件
      </button>
    </div>
  );
}
export function Reminders() {
  const u = useUI(),
    { s, online, device: d, checking } = useRun();
  const p = s.poll,
    selected = focusList(s),
    actual = selected.filter(liveNo).length;
  const channels = [
    ['replies', '订阅更新', '普通新回复'],
    ['author', 'PO 更新', '楼主发出新回复'],
  ];
  const last = Math.max(d.check || 0, s.lastCheck || 0);
  useEffect(() => {
    void device();
  }, []);
  const request = async (cmd: string, arg = '') => {
    if (!native) {
      u.show('Android 系统提醒', <Downloads />);
      return;
    }
    try {
      const r = await ask(cmd, { channel: arg });
      if (r.text) u.tip(r.text);
      await device();
    } catch (e) {
      u.tip((e as Error).message);
    }
  };
  const test = async () => {
    if (native) return request('test');
    u.tip('网页预览仅提供站内消息，系统通知请在安卓端测试');
  };
  return (
    <>
      <Title title="消息提醒">
        <IconButton label="消息中心" onClick={() => u.go({ name: 'inbox' })}>
          <Mail size={21} />
        </IconButton>
      </Title>
      <div className="scroll settings">
        <div className="group">
          <SwitchRow
            label="自动检查新消息"
            hint={p.on ? (online ? '已开启' : '离线时暂停') : '关闭后仍可手动检查'}
            checked={p.on}
            action={() => {
              update({ on: !p.on });
              if (!p.on && native && !d.allowed) void request('permission');
            }}
          />
          <Row
            icon={<AlarmClock />}
            label="检查间隔"
            hint={'前台 ' + p.minutes + ' 分钟 · Android 后台至少 ' + Math.max(15, p.minutes) + ' 分钟'}
            go={() => u.show('设置检查间隔', <Interval />)}
          />
        </div>
        <h4>检查范围</h4>
        <div className="group">
          <SwitchRow
            label="检查全部订阅"
            hint={p.all ? '已开启 · 使用完整订阅列表' : '已关闭 · 仅检查单独的提醒名单'}
            checked={p.all}
            action={() => update({ all: !p.all })}
          />
          <Row
            label="单独提醒名单"
            icon={<BellPlus />}
            hint={p.all ? '名单已保留，切换范围后使用' : '可添加未订阅的串'}
            tail={
              <span className="trail">
                {p.list.filter((k) => shown(s, k)).length} 串<ChevronRight size={16} />
              </span>
            }
            go={() => u.go({ name: 'list' })}
          />
        </div>
        <p className="exp">
          当前检查{p.all ? '全部订阅' : '独立名单'}中的 {selected.length} 串，含 {actual} 条真实 X
          岛串。示例串不发起网络请求。
        </p>
        <h4>触发与通知</h4>
        <div className="group">
          <Row
            icon={<SlidersHorizontal />}
            label="提醒条件"
            hint={[
              p.replies && '新回 ' + p.replies + ' 楼',
              p.po && 'PO ' + p.po + ' 楼',
              p.words && '新增 ' + p.words + ' 字',
            ]
              .filter(Boolean)
              .join(' 或 ')}
            go={() => u.show('提醒条件', <Criteria />)}
          />
          <Row
            icon={<Smartphone />}
            label="Android 系统通知"
            hint={
              native ? (d.allowed ? '已允许 · 点此调整权限' : '未开启 · 点此授权') : '安装 Android 版后可用'
            }
            go={() => request(native && !d.allowed ? 'permission' : 'settings')}
          />
          {channels.map(([k, label, hint]) => (
            <Row
              key={k}
              icon={k === 'author' ? <UserRound /> : <Bell />}
              label={label + '渠道'}
              hint={native ? (d.channels?.[k] ? '已开启' : '系统未开启') + ' · 点此设置声音和振动' : hint}
              go={() => request('channel', k)}
            />
          ))}
          <Row icon={<BellRing />} label="发送本机测试通知" go={test} />
        </div>
        <p className="exp">
          {native
            ? 'Android 后台周期任务受省电策略影响。' +
              (p.on && actual ? (d.scheduled ? '后台任务已注册。' : '等待注册后台任务。') : '')
            : '网页体验只在页面打开时检查公开内容。后台检查和系统通知由 Android 版提供。'}
        </p>
        <button
          className="primary wide"
          disabled={checking || d.checking || !online}
          onClick={() =>
            checkNow()
              .then(u.tip)
              .catch((e) => u.tip(e.message))
          }
        >
          <RefreshCw size={17} className={checking || d.checking ? 'spin' : ''} />
          {checking || d.checking ? '正在检查…' : online ? '立即检查' : '离线时暂停检查'}
        </button>
        <p className="ending">
          {last ? '上次检查 ' + localTime(last) : '尚未检查'}
          {d.failures ? ' · ' + d.failures + ' 串检查失败' : ''}
          {d.remaining ? ' · 余 ' + d.remaining + ' 串下次继续' : ''}
        </p>
      </div>
    </>
  );
}
export function WaitList() {
  const { s, live, online } = useRun(),
    u = useUI();
  const keys = Array.from(
    new Set([
      ...s.poll.list,
      ...s.follow,
      ...Object.keys(s.links),
      ...Object.keys(s.archive),
      ...Object.keys(live),
      ...Object.keys(stock),
    ]),
  );
  const [query, set] = useState(''),
    [busy, wait] = useState(false);
  const list = keys
    .filter((k) => shown(s, k))
    .map((k) => meta(k))
    .filter((t) => t && (t.title + t.id).includes(query.trim()));
  return (
    <>
      <Title title="单独提醒名单">
        <button className="tiny blue" onClick={u.back}>
          完成
        </button>
      </Title>
      <div className="scroll settings">
        <p className="note">
          {s.poll.all
            ? '当前按全部订阅检查。关闭「检查全部订阅」后，才会使用这份名单。'
            : '只检查这里勾选的串。添加与移除不改变你的订阅。'}
        </p>
        <input value={query} placeholder="筛选，或输入 X 岛串号" onChange={(e) => set(e.target.value)} />
        {online && /^[1-9]\d{2,9}$/.test(query) && !keys.includes('x' + query) && (
          <button
            className="moreBtn"
            disabled={busy}
            onClick={async () => {
              wait(true);
              try {
                const t = await loadPage('x' + query);
                remember(t);
                notifyKey(t.key);
                set('');
                u.tip('已加入提醒名单');
              } catch (e) {
                u.tip((e as Error).message);
              } finally {
                wait(false);
              }
            }}
          >
            {busy ? '正在读取…' : '添加 X 岛 No.' + query}
          </button>
        )}
        <h4>已选 {s.poll.list.filter((k) => shown(s, k)).length} 串</h4>
        <div className="group">
          {list.map((t) => {
            if (!t) return null;
            return (
              <button
                className="option"
                key={t.key}
                role="checkbox"
                aria-checked={s.poll.list.includes(t.key)}
                onClick={() => notifyKey(t.key)}
              >
                <span className="grow">
                  <b>{t.title}</b>
                  <small>
                    {describe(t)} · No.{t.id}
                    {s.follow.includes(t.key) ? ' · 已订阅' : ''}
                  </small>
                </span>
                <i className={'tick ' + (s.poll.list.includes(t.key) ? 'checked' : '')}>
                  <Check size={15} />
                </i>
              </button>
            );
          })}
        </div>
      </div>
    </>
  );
}
export function Cookies() {
  const u = useUI(),
    { device: d, online } = useRun();
  useEffect(() => {
    void device();
  }, []);
  function act(cmd: string, i?: number) {
    if (!native) {
      const prompt = cmd === 'login' ? '登录获取饼干' : cmd === 'qr' ? '二维码导入' : '手动导入';
      u.show(
        prompt,
        <div className="formBody">
          <div className="shield">
            <ShieldCheck size={30} />
          </div>
          <h3>仅在 Android 本机处理</h3>
          <p className="note">
            {cmd === 'login'
              ? '在安卓版输入 X 岛邮箱、密码和图形验证码，直连原站登录。查看账号下的饼干，选择需要的编号导入。登录会话仅临时使用。'
              : cmd === 'qr'
                ? '从手机选择自己导出的饼干二维码图片。在设备内解码，图片不会上传。'
                : '在手机的安全输入框内粘贴自己的 userhash、Cookie 或导出的 JSON，可自定备注。'}
          </p>
          <p className="note">网页预览不接收真实账号或饼干。</p>
          {!portable && (
            <a className="primary wide" href="./Bodao-Android.apk" download>
              <Smartphone size={18} />
              下载 Android 测试版
            </a>
          )}
        </div>,
      );
      return;
    }
    void ask(cmd, { index: i })
      .then(device)
      .catch((e) => u.tip(e.message));
  }
  return (
    <>
      <Title title="饼干管理" />
      <div className="scroll settings">
        <div className="privacy">
          <ShieldCheck />
          <div>
            <b>仅保存在本机</b>
            <p>饼干在 Android 密钥库保护下加密保存，账号密码不落盘。一次只启用一枚饼干。</p>
          </div>
        </div>
        <h4>我的饼干 · {d.names.length}</h4>
        <div className="group">
          {!d.names.length && (
            <Row icon={<Cookie />} label="当前匿名浏览" hint="部分版块、发串和回复需要饼干" />
          )}
          {!!d.names.length && (
            <Row
              icon={<Globe />}
              label="匿名浏览"
              go={() => act('select', -1)}
              tail={d.selected === -1 ? <Check /> : null}
            />
          )}
          {d.names.map((name, i) => (
            <div className="row" key={i}>
              <div className="grow">
                <Row
                  icon={<Cookie />}
                  label={name}
                  hint={d.selected === i ? '正在使用' : '点击切换'}
                  go={() => act('select', i)}
                  tail={d.selected === i ? <Check /> : null}
                />
              </div>
              <IconButton label={'移除' + name} onClick={() => act('delete', i)}>
                <Trash2 size={18} />
              </IconButton>
            </div>
          ))}
        </div>
        <h4>添加饼干</h4>
        <div className="group">
          <Row
            label="登录获取饼干"
            icon={<KeyRound />}
            hint="登录 X 岛账号，从列表中选择"
            go={() => act('login')}
            disabled={!online}
          />
          <Row
            label="手动导入"
            icon={<Clipboard />}
            hint="粘贴 Cookie、userhash 或 JSON"
            go={() => act('import')}
          />
          <Row label="从二维码图片导入" icon={<QrCode />} hint="相册选择，本机识别" go={() => act('qr')} />
        </div>
        <p className="exp">
          {native
            ? '请只导入自己的饼干。退出当前饼干后将匿名请求公开内容。'
            : '这是安全流程预览，请勿在网页中粘贴饼干。真实导入、登录与身份切换仅在 Android 端完成。'}
        </p>
      </div>
    </>
  );
}
export function Preferences() {
  const { s } = useRun();
  return (
    <>
      <Title title="阅读与屏蔽" />
      <div className="scroll settings">
        <h4>阅读偏好</h4>
        <div className="group">
          <SwitchRow label="深色模式" checked={s.dark} action={() => edit({ dark: !s.dark })} />
          <SwitchRow label="降低画面亮度" checked={s.nightDim} action={() => edit({ nightDim: !s.nightDim })} />
          <SwitchRow label="隐藏配图" checked={s.noPics} action={() => edit({ noPics: !s.noPics })} />
          <div className="range">
            <label>
              正文字号 · {s.font} px
              <input
                type="range"
                min="14"
                max="24"
                value={s.font}
                onChange={(e) => edit({ font: +e.target.value }, true)}
              />
            </label>
            <label>
              行距 · {s.line.toFixed(2)} 倍
              <input
                type="range"
                min="1.4"
                max="2.3"
                step=".02"
                value={s.line}
                onChange={(e) => edit({ line: +e.target.value }, true)}
              />
            </label>
            <p style={{ fontSize: s.font, lineHeight: s.line }}>
              风把书页吹得哗啦响，抬头的时候，海面已经变成了金色。
            </p>
          </div>
        </div>
        <h4>已屏蔽 · {s.hidden.length + s.muted.length}</h4>
        <div className="group">
          {s.hidden.map((k) => (
            <Row
              key={k}
              label={meta(k)?.title || k}
              icon={<X />}
              tail="解除"
              go={() => edit({ hidden: s.hidden.filter((x) => x !== k) })}
            />
          ))}
          {s.muted.map((k) => (
            <Row
              key={k}
              label={k}
              icon={<UserRound />}
              tail="解除"
              go={() => edit({ muted: s.muted.filter((x) => x !== k) })}
            />
          ))}
          {!s.muted.length && !s.hidden.length && <p className="note inset">暂无屏蔽的串或用户。</p>}
        </div>
      </div>
    </>
  );
}
