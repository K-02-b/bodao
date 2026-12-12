"""Run the anonymous preview reader against fictional public HTML with no network."""

import importlib.util
from contextlib import closing
from pathlib import Path
from unittest import TestCase, main
from unittest.mock import patch

import httpx
from lxml import html

spec = importlib.util.spec_from_file_location(
    "bodao_preview", Path(__file__).resolve().parents[1] / "server.py"
)
preview = importlib.util.module_from_spec(spec)
spec.loader.exec_module(preview)
markup = """
<div>
<article class="h-threads-item h-threads-item-index" data-threads-id="123">
<span class="h-threads-info-uid">ID:OP7</span>
<div class="h-threads-info-title">无标题</div>
<div class="h-threads-content">第一行<br>第二行<script>removed()</script></div>
<span class="h-threads-tips">1,300 篇被省略</span>
<div class="h-threads-item-reply" data-threads-id="9999999">
 <span class="h-threads-content">Tips</span>
</div>
<div class="h-threads-item-reply" data-threads-id="126">
 <span class="h-threads-info-uid">ID:OP7</span><span class="h-threads-content">补记</span>
</div>
<div class="h-threads-item-reply" data-threads-id="129">
 <span class="h-threads-info-uid">ID:somebody</span><span class="h-threads-content">跟帖</span>
</div>
</article>
<a href="/t/123?page=3">末页</a>
</div>"""


def load(response):
    return patch.object(preview.httpx, "stream", return_value=closing(response))


class PreviewTest(TestCase):
    def setUp(self):
        preview.CACHE.clear()
        preview.AFTER = 0

    def read(self, page=1):
        return preview.public_read("/read/thread", {"no": ["123"], "page": [str(page)]})

    def test_board_and_thread(self):
        topic = preview.parse_board(html.fromstring(markup))["items"][0]
        self.assertEqual(topic["no"], 123)
        self.assertEqual(topic["body"], "第一行\n第二行")
        self.assertEqual(topic["title"], "")
        self.assertEqual(topic["replies"], 1302)
        doc = preview.parse_thread(html.fromstring(markup), 123, 1)
        self.assertEqual(doc["pages"], 3)
        self.assertEqual([p["po"] for p in doc["replies"]], [True, False])
        self.assertIsNone(preview.parse_thread(html.fromstring(markup), 456, 1))

    def test_anonymous_request_and_cache(self):
        with load(httpx.Response(200, content=markup.encode())) as call:
            first = self.read()
            self.assertEqual(self.read(), first)
            call.assert_called_once()
            self.assertEqual(
                call.call_args.args, ("GET", "https://www.nmbxd1.com/t/123?page=1")
            )
            self.assertEqual(set(call.call_args.kwargs["headers"]), {"User-Agent"})
            self.assertFalse(call.call_args.kwargs["follow_redirects"])

    def test_empty_or_wrong_content(self):
        for data in (b"", b" ", b"<div>Empty</div>", b"<html>Try later</html>"):
            preview.AFTER = 0
            with (
                load(httpx.Response(200, content=data)),
                self.assertRaises(preview.Unavailable),
            ):
                self.read()
            self.assertFalse(preview.CACHE)

    def test_repeated_page_stops_archive(self):
        with load(httpx.Response(200, content=markup.encode())):
            self.read()
        preview.AFTER = 0
        with (
            load(httpx.Response(200, content=markup.encode())),
            self.assertRaises(preview.Unavailable),
        ):
            self.read(2)
        self.assertEqual(len(preview.CACHE), 1)

    def test_rate_limit(self):
        with load(httpx.Response(429, headers={"retry-after": "90"})) as call:
            for _ in range(2):
                with self.assertRaises(preview.Unavailable):
                    self.read()
            call.assert_called_once()
        self.assertFalse(preview.CACHE)

    def test_board_selector_and_page_numbers(self):
        with patch.object(preview.httpx, "stream") as call:
            for path, query in (
                ("/read/board", {"name": ["not a board"]}),
                ("/read/thread", {"no": ["9999999"]}),
                ("/read/thread", {"no": ["123"], "page": ["0"]}),
            ):
                with self.assertRaises(ValueError):
                    preview.public_read(path, query)
            call.assert_not_called()


if __name__ == "__main__":
    main()
