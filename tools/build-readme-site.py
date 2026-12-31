#!/usr/bin/env python3
"""Render README.md and README.en.md as the home pages of bentv.cn.

    tools/build-readme-site.py

Writes site/index.html (Chinese) and site/en/index.html (English), copies the icon they show
into site/brand/, and leaves everything else in site/ (the install guide, agent.md, scripts,
downloads and icons) where it is. Run again whenever a README changes, then deploy the site.
Relative links in the READMEs are pointed at the website: images under site/img/ to /img/,
the agent guides to /agent.md, and the repo docs to GitHub.
"""
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SITE = ROOT / "site"
REPO = "https://github.com/wearebug/BenTV"

# Relative paths in the READMEs, as they resolve on the website.
SITE_IMAGES = "site/img/"

PAGES = [
    {
        "src": "README.md",
        "out": SITE / "index.html",
        "lang": "zh-CN",
        "title": "BenTV电视桌面",
        "desc": "BenTV电视桌面是基于 Aerial 的开源 Android TV 桌面，增加小柚投屏和野草助手，支持小米、TCL、创维、索尼等国产电视。",
        "canonical": "https://bentv.cn/",
        "home": "https://bentv.cn/",
    },
    {
        "src": "README.en.md",
        "out": SITE / "en" / "index.html",
        "lang": "en",
        "title": "BenTV Home",
        "desc": "BenTV Home is an open-source Android TV home screen based on Aerial, with Xiaoyou Cast and Yecao Assistant.",
        "canonical": "https://bentv.cn/en/",
        "home": "https://bentv.cn/en/",
    },
]

TEMPLATE = """<!doctype html>
<html lang="{lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title}</title>
<meta name="description" content="{desc}">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{desc}">
<meta property="og:type" content="website">
<meta property="og:url" content="{canonical}">
<meta property="og:image" content="https://bentv.cn/img/home.jpg">
<meta name="theme-color" content="#ffffff">
<link rel="canonical" href="{canonical}">
<link rel="alternate" hreflang="zh" href="https://bentv.cn/">
<link rel="alternate" hreflang="en" href="https://bentv.cn/en/">
<link rel="alternate" hreflang="x-default" href="https://bentv.cn/en/">
<link rel="icon" href="/favicon.svg" type="image/svg+xml">
<link rel="stylesheet" href="/readme.css?v=1">
</head>
<body>
<main class="markdown-body">
{body}
</main>
</body>
</html>
"""


def render(text: str) -> str:
    """GitHub-flavoured Markdown to an HTML fragment, with code highlighting."""
    proc = subprocess.run(
        ["pandoc", "-f", "gfm", "-t", "html5", "--wrap=none", "--syntax-highlighting=pygments"],
        input=text,
        capture_output=True,
        text=True,
        encoding="utf-8",
    )
    if proc.returncode != 0:
        sys.exit(f"pandoc failed: {proc.stderr.strip()}")
    return proc.stdout.strip()


def map_link(url: str, lang: str) -> str:
    """Where a relative README link points on the website (or at GitHub)."""
    if re.match(r"^(?:[a-z][a-z0-9+.-]*:|//|#)", url):
        return url
    path, hash_mark, frag = url.partition("#")
    suffix = hash_mark + frag
    if path == "README.en.md":
        return "/en/" + suffix
    if path == "README.md":
        return "/" + suffix
    if path.startswith(SITE_IMAGES):
        return "/img/" + path[len(SITE_IMAGES):] + suffix
    if path == "site/agent.md":
        return "/agent.md" + suffix
    if path == "site/en/agent.md":
        return "/en/agent.md" + suffix
    if path == "docs/brand/icon.png":
        return "/brand/icon.png"
    if path.startswith("docs/"):
        if path.endswith("/"):
            return f"{REPO}/tree/main/{path.rstrip('/')}{suffix}"
        return f"{REPO}/blob/main/{path}{suffix}"
    if path in ("LICENSE", "FONT-LICENSE-OFL.txt"):
        return f"{REPO}/blob/main/{path}{suffix}"
    if path.startswith("site/"):
        return "/" + path[len("site/"):] + suffix
    print(f"warning: {lang}: relative link not mapped: {url}", file=sys.stderr)
    return f"{REPO}/blob/main/{path}{suffix}"


def rewrite_links(html: str, lang: str) -> str:
    def sub(m):
        attr, quote, url = m.group(1), m.group(2), m.group(3)
        return f"{attr}={quote}{map_link(url, lang)}{quote}"

    return re.sub(r'\b(href|src)=(["\'])(.*?)\2', sub, html)


def main() -> None:
    if shutil.which("pandoc") is None:
        sys.exit("pandoc is required (brew install pandoc)")
    # The README header shows docs/brand/icon.png; the site serves it at /brand/icon.png.
    (SITE / "brand").mkdir(parents=True, exist_ok=True)
    shutil.copyfile(ROOT / "docs" / "brand" / "icon.png", SITE / "brand" / "icon.png")
    for page in PAGES:
        text = (ROOT / page["src"]).read_text(encoding="utf-8")
        body = rewrite_links(render(text), page["lang"])
        page["out"].parent.mkdir(parents=True, exist_ok=True)
        page["out"].write_text(TEMPLATE.format(body=body, **page), encoding="utf-8")
        print(f"{page['src']} -> {page['out'].relative_to(ROOT)} ({len(body)} bytes of HTML)")


if __name__ == "__main__":
    main()
