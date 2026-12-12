"""泊岛原型。只开放静态输出和公开版块的匿名只读入口，不转发请求头或 Cookie。"""

from __future__ import annotations

import argparse
import json
import re
import time
from collections import OrderedDict
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Lock
from urllib.parse import parse_qs, quote, urlsplit

import httpx
from lxml import etree, html

ROOT = Path(__file__).resolve().parent / "release"
BASE = "https://www.nmbxd1.com"
BOARDS = (
    "综合版1",
    "技术宅",
    "规则怪谈",
    "创作茶水间",
    "跑团",
    "文学",
    "游戏综合",
    "数码",
    "宠物",
    "社畜",
)
CACHE = OrderedDict()
LOCK = Lock()
AFTER = 0.0


def select(node, name):
    return node.xpath(
        './/*[contains(concat(" ",normalize-space(@class)," "), $name)]',
        name=" " + name + " ",
    )


def field(node, name):
    child = select(node, name)
    return child[0].text_content().strip() if child else ""


def post(node, op=False):
    jid = node.get("data-threads-id", "")
    if not jid.isdigit() or jid == "9999999":
        return
    parts = select(node, "h-threads-content")
    if not parts:
        return
    content = parts[0]
    for e in content.xpath(".//script|.//style"):
        e.drop_tree()
    for e in content.xpath(".//br"):
        e.tail = "\n" + (e.tail or "")
    words = re.sub(
        r"\n{3,}",
        "\n\n",
        "\n".join(l.strip() for l in content.text_content().splitlines()),
    ).strip()
    author = field(node, "h-threads-info-uid")
    raw_date = field(node, "h-threads-info-createdat")
    stamp = re.sub(r"\(.\)", " ", raw_date)[:16]
    token = re.search(r"ID\s*[:：]\s*([^\s(]{1,16})", author)
    title = field(node, "h-threads-info-title")
    return {
        "no": int(jid),
        "author": token[1] if token else "匿名",
        "po": op or "(PO主)" in author,
        "title": (title[:64] if title and title not in ("无标题", "Tips") else ""),
        "time": stamp,
        "body": words[:24000]
        or ("[图片，请前往原站查看]" if select(node, "h-threads-img") else "[无正文]"),
    }


def parse_board(root):
    result = []
    for node in select(root, "h-threads-item-index"):
        info = post(node, True)
        if not info:
            continue
        hint = field(node, "h-threads-tips")
        match = re.search(r"([\d,]+)\s*篇被省略", hint)
        count = sum(
            block.get("data-threads-id") != "9999999"
            for block in select(node, "h-threads-item-reply")
        )
        if match:
            count += int(match[1].replace(",", ""))
        info.update(replies=count)
        result.append(info)
    return {"items": result}


def parse_thread(root, tid, page):
    nodes = [
        x
        for x in select(root, "h-threads-item")
        if x.get("data-threads-id") == str(tid)
    ]
    if not nodes:
        return
    head = post(nodes[0], True)
    if not head:
        return
    replies = []
    for node in select(root, "h-threads-item-reply"):
        item = post(node)
        if item:
            if head["author"] != "匿名":
                item["po"] = head["author"] == item["author"]
            replies.append(item)
    pages = [
        int(m[1])
        for a in root.xpath("//a/@href")
        if (m := re.search(rf"/t/{tid}\?page=(\d+)", a))
    ]
    return {"op": head, "replies": replies, "page": page, "pages": max([page, *pages])}


class Unavailable(Exception):
    pass


def public_read(route, q):
    global AFTER
    page = int(q.get("page", ["1"])[0])
    if route == "/read/board":
        name = q["name"][0]
        if name not in BOARDS or not 1 <= page <= 100:
            raise ValueError
        url = BASE + "/f/" + quote(name) + (f"?page={page}" if page != 1 else "")
    elif route == "/read/thread":
        tid = int(q["no"][0])
        if not (0 < tid < 2**31 and tid != 9999999 and 1 <= page <= 20000):
            raise ValueError
        url = BASE + f"/t/{tid}?page={page}"
    else:
        raise ValueError
    with LOCK:
        now = time.monotonic()
        prior = CACHE.get(url)
        if prior and now - prior[0] < 45:
            return prior[1]
        if AFTER - now > 4:
            raise Unavailable("原站暂时限制访问，请稍后再试。")
        if AFTER > now:
            time.sleep(AFTER - now)
        AFTER = time.monotonic() + 2.5
        with httpx.stream(
            "GET",
            url,
            timeout=12,
            follow_redirects=False,
            headers={"User-Agent": "Bodao/0.1 public text reader"},
        ) as res:
            if res.status_code in (429, 503):
                retry = res.headers.get("retry-after", "60")
                AFTER = time.monotonic() + max(
                    int(retry) if retry.isdecimal() else 60, 60
                )
            if res.status_code != 200:
                raise Unavailable("暂时无法读取这一页，可能需要登录原站。")
            raw = bytearray()
            for chunk in res.iter_bytes():
                raw.extend(chunk)
                if len(raw) > 4_000_000:
                    raise Unavailable("页面过大，请在原站打开。")
        try:
            root = html.fromstring(raw.decode("utf8", "replace"))
        except (etree.ParserError, etree.XMLSyntaxError, ValueError) as exc:
            raise Unavailable("原站未返回可用的页面，已归档的内容仍可阅读。") from exc
        payload = (
            parse_board(root)
            if route == "/read/board"
            else parse_thread(root, tid, page)
        )
        if not payload or ("items" in payload and not payload["items"]):
            raise Unavailable("这页没有可公开阅读的内容，请切换版块或在原站打开。")
        if route == "/read/thread" and page > 1:
            if not payload["replies"]:
                raise Unavailable("暂无更多公开回复。")
            prev = CACHE.get(BASE + f"/t/{tid}?page={page - 1}")
            if prev and [r["no"] for r in prev[1]["replies"]] == [
                r["no"] for r in payload["replies"]
            ]:
                raise Unavailable("原站返回了重复页，已暂停保存。请前往原站查看。")
        CACHE[url] = (time.monotonic(), payload)
        while len(CACHE) > 20:
            CACHE.popitem(last=False)
        return payload


class Handler(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kw):
        super().__init__(*args, directory=str(ROOT), **kw)

    def log_message(self, *args):
        pass

    def end_headers(self):
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Referrer-Policy", "no-referrer")
        self.send_header(
            "Cache-Control",
            "no-store" if self.path.startswith("/read/") else "no-cache",
        )
        self.send_header("Permissions-Policy", "camera=(),microphone=(),geolocation=()")
        super().end_headers()

    def list_directory(self, path):
        self.send_error(404)

    def reply(self, code, obj):
        body = json.dumps(obj, ensure_ascii=False).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        req = urlsplit(self.path)
        if req.path.startswith("/read/"):
            if self.headers.get("Sec-Fetch-Site") == "cross-site":
                return self.reply(403, {"error": "仅限应用内读取。"})
            try:
                self.reply(200, public_read(req.path, parse_qs(req.query)))
            except (ValueError, KeyError, IndexError):
                self.reply(400, {"error": "版块或页码不对。"})
            except Unavailable as error:
                self.reply(503, {"error": str(error)})
            except (httpx.HTTPError, OSError):
                self.reply(502, {"error": "连接原站失败，已归档的页面仍可阅读。"})
        else:
            super().do_GET()


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=3000)
    args = parser.parse_args()
    print("泊岛本地预览", args.host, args.port, flush=True)
    ThreadingHTTPServer((args.host, args.port), Handler).serve_forever()
