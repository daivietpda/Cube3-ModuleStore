#!/usr/bin/env python3
"""Fetches app/assets/tv360-channels.tsv and tv360-films.tsv from TV360's public pages.

Installed modules read tv360-films.tsv from the main branch, so pushing a new one is enough.
It takes about 45 minutes: robots.txt asks for 5 seconds between requests, and the sitemap has
films that are gone, so each one's page is opened.
Lines are "number<TAB>name<TAB>picture<TAB>1 when free", as Channels.java reads them.
"""
import html
import json
import pathlib
import re
import sys
import time
import urllib.request

SITE = "https://tv360.vn"
ASSETS = pathlib.Path(__file__).resolve().parent / "assets"
PAUSE = 5


def get(url):
    request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(request, timeout=30) as answer:
        return answer.read().decode("utf-8")


def page(path):
    time.sleep(PAUSE)
    data = re.search(r'<script id="__NEXT_DATA__"[^>]*>(.*?)</script>', get(SITE + path), re.S)
    return json.loads(data.group(1)) if data else {}


def walk(node):
    """All objects in the page's data."""
    if isinstance(node, dict):
        yield node
        for value in node.values():
            yield from walk(value)
    elif isinstance(node, list):
        for value in node:
            yield from walk(value)


def items(data, kind):
    """number -> (name, picture, free) of the channels (LIVE) or films (FILM) in a page."""
    found = {}
    for node in walk(data):
        link = node.get("link") or ""
        number = re.search({"LIVE": r"/tv/[^?]+\?ch=(\d+)", "FILM": r"/movie/[^?]+\?m=(\d+)"}[kind], link)
        name = " ".join((node.get("name") or "").split())
        picture = node.get("coverImage") or ""
        if number and name and picture.startswith("https://"):
            found[int(number.group(1))] = (name, picture, "1" if node.get("isFree") else "0")
    return found


def write(name, found, enough):
    if len(found) < enough:
        sys.exit(f"Only {len(found)} in {name}, keeping the old list")
    ASSETS.mkdir(exist_ok=True)
    with open(ASSETS / name, "w", encoding="utf-8", newline="\n") as out:
        for number, values in sorted(found.items()):
            out.write("\t".join((str(number), *values)) + "\n")
    print(f"{name}: {len(found)}")


write("tv360-channels.tsv", items(page("/tv"), "LIVE"), 100)

films = items(page("/movies"), "FILM")
sitemap = html.unescape(get(SITE + "/sitemap.xml"))
lists = {}
for path in re.findall(r"<loc>https://tv360\.vn(/movies/[^<]+)", sitemap):
    lists.setdefault(re.search(r"[?&]c=([^&]+)", path + "&c=").group(1), path)
for path in lists.values():
    try:
        before = len(films)
        films.update(items(page(urllib.request.quote(path, safe="/?&=%")), "FILM"))
        print(len(films) - before, "new in", path, flush=True)
    except (OSError, ValueError) as error:
        print("skipped", path, error, file=sys.stderr, flush=True)

older = {}
for slug, query in re.findall(r"/movie/([^?<]+)\?([^<]*)", sitemap):
    number = re.search(r"(?:^|&)m=(\d+)", query)
    if number and int(number.group(1)) not in films:
        older[int(number.group(1))] = slug
print(len(films), "films, checking", len(older), "older ones", flush=True)
for number, slug in sorted(older.items(), reverse=True):
    try:
        film = page(f"/movie/{slug}?m={number}")["props"]["pageProps"]["filmDetail"]["detail"]
        film["link"] = f"/movie/{slug}?m={number}"
        films.update(items(film, "FILM"))
    except (OSError, ValueError, KeyError, TypeError):
        pass  # Most are 404: TV360 no longer has them.
write("tv360-films.tsv", films, 100)
