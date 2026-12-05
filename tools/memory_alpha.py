#!/usr/bin/env python3
"""Fetch episode summaries from Memory Alpha.

The original Trek Episode Guide used Memory Alpha descriptions, which are
considerably longer than the one-paragraph TVMaze summaries used by the first
version of this rewrite. This module provides the Memory Alpha importer for
tools/generate_episode_data.py.
"""

from __future__ import annotations

import html
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

MEMORY_ALPHA_BASE = "https://memory-alpha.fandom.com/api.php"
BATCH_SIZE = 50
USER_AGENT = "TrekEpisodeGuideDataBuilder/1.0"


def fetch_json(url: str):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    last_error = None
    for attempt in range(4):
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                return json.loads(response.read().decode("utf-8"))
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as error:
            last_error = error
            time.sleep(1 + attempt * 2)
    raise RuntimeError(f"Could not fetch {url}: {last_error}")


def clean_wikitext(text: str) -> str:
    text = re.sub(r"<!--.*?-->", "", text, flags=re.DOTALL)
    text = re.sub(r"\[\[(?:File|Image|Category):.*?\]\]", "", text,
                  flags=re.IGNORECASE | re.DOTALL)

    # Resolve templates that occur frequently in episode summaries.
    def replace_template(match):
        parts = [part.strip() for part in match.group(1).split("|")]
        name = parts[0].lower()
        arguments = [part for part in parts[1:] if part]

        if name in ("uss", "iss"):
            return arguments[0] if arguments else ""
        if name in ("dis", "disambig"):
            return arguments[0] if arguments else ""
        if name in ("mu", "e", "s", "y", "b", "class", "small", "alt", "l"):
            return arguments[-1] if arguments else ""
        if name in ("enterprise", "voyager", "defiant", "discovery"):
            return parts[0]
        if name == "'":
            return "'"
        if name == "nbsp":
            return " "

        if not arguments:
            if name in ("clear", "void", "-"):
                return ""
            if name.upper() in ("TOS", "TAS", "TNG", "DS9", "VOY", "ENT"):
                return name.upper()
            aliases = {
                "padd": "PADD",
                "co2": "CO2",
                "enterprisenx": "Enterprise",
                "columbianx": "Columbia",
                "warship voyager": "Voyager",
                "negh'var warship": "Negh'Var",
            }
            if name in aliases:
                return aliases[name]
            # Most remaining no-argument templates are names, ranks, or ship
            # names. Rendering the template name is better than dropping it.
            return parts[0].title()

        return ""

    # Resolve templates from the inside out.
    previous = None
    while previous != text:
        previous = text
        text = re.sub(r"\{\{([^{}]*)\}\}", replace_template, text)

    text = re.sub(r"<ref[^>]*>.*?</ref>", "", text, flags=re.IGNORECASE | re.DOTALL)
    text = re.sub(r"<ref[^>]*/>", "", text, flags=re.IGNORECASE)

    def replace_link(match):
        target = match.group(1)
        if "|" in target:
            target = target.split("|")[-1]
        return target

    text = re.sub(r"\[\[([^\[\]]+)\]\]", replace_link, text)
    text = re.sub(r"\[https?://[^\s\]]+ ([^\]]+)\]", r"\1", text)
    text = re.sub(r"<[^>]+>", "", text)
    text = text.replace("[[", "").replace("]]", "").replace("{{", "").replace("}}", "")
    text = re.sub(r"(?<=\w)''(?=\w)", "'", text)
    text = text.replace("'''", "").replace("''", "")
    text = re.sub(r"^=+.*?=+\s*$", "", text, flags=re.MULTILINE)
    text = html.unescape(text)

    lines = []
    for line in text.splitlines():
        stripped = line.strip()
        if not stripped:
            lines.append("")
            continue
        if stripped.startswith(":") or stripped.startswith(">"):
            continue
        lines.append(stripped)

    text = "\n".join(lines)
    text = re.sub(r"[ \t]+", " ", text)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()


def _description_from_section(section: str) -> str:
    section = clean_wikitext(section)
    paragraphs = [paragraph.strip() for paragraph in re.split(r"\n\s*\n", section)
                  if paragraph.strip()]

    useful = []
    for paragraph in paragraphs:
        if len(paragraph) < 40:
            continue
        if paragraph.lower().startswith(("this article", "for the", "see ")):
            continue
        useful.append(paragraph)

    text = "\n\n".join(useful)
    return text.strip()


def extract_description(wikitext: str) -> str:
    first_heading = re.search(r"^==[^=].*?==\s*$", wikitext, flags=re.MULTILINE)
    lead_section = wikitext[:first_heading.start()] if first_heading else wikitext

    summary = re.search(r"^==\s*Summary\s*==\s*$", wikitext,
                        flags=re.IGNORECASE | re.MULTILINE)
    summary_text = ""
    if summary:
        start = summary.end()
        next_heading = re.search(r"^==[^=].*?==\s*$", wikitext[start:],
                                 flags=re.MULTILINE)
        summary_section = wikitext[start:start + next_heading.start()] if next_heading else wikitext[start:]
        summary_text = _description_from_section(summary_section)

    lead_text = _description_from_section(lead_section)

    # Some very recent episodes have an empty Summary section but a usable
    # lead paragraph. Prefer the populated summary, otherwise use whichever
    # source has more text.
    if len(summary_text) >= 200:
        return summary_text
    if len(lead_text) > len(summary_text):
        return lead_text
    return summary_text


def extract_stardate(wikitext: str):
    """Extract the stardate from the episode infobox, if there is one."""
    match = re.search(r"^\|\s*date\s*=\s*([^\n]+)", wikitext,
                      flags=re.IGNORECASE | re.MULTILINE)
    if not match:
        return None

    value = match.group(1)
    value = re.sub(r"<ref[^>]*>.*?</ref>", "", value,
                   flags=re.IGNORECASE | re.DOTALL)
    value = re.sub(r"<ref[^>]*/>", "", value, flags=re.IGNORECASE)
    value = re.sub(r"\[\[[^\]|]+\|([^\]]+)\]\]", r"\1", value)
    value = re.sub(r"\[\[([^\]]+)\]\]", r"\1", value)

    # Values such as "1739.12/2259.42" contain two dates; the first one is the
    # stardate. Parenthesized calendar dates can be ignored.
    value = value.split("(")[0].split("/")[0]

    number = re.search(r"\d+(?:\.\d+)?", value)
    if not number:
        return None

    raw = number.group(0)
    stardate = float(raw)
    if stardate <= 0:
        return None

    # A plain four-digit value is normally a calendar year (for example
    # "[[2399]]" for Picard), not a stardate.
    if "." not in raw and 1900 <= stardate <= 3300:
        return None

    return stardate


def extract_year(wikitext: str):
    """Extract the in-universe year from the episode infobox."""
    match = re.search(r"^\|\s*date\s*=\s*([^\n]+)", wikitext,
                      flags=re.IGNORECASE | re.MULTILINE)
    if not match:
        return None

    value = match.group(1)
    value = re.sub(r"<ref[^>]*>.*?</ref>", "", value,
                   flags=re.IGNORECASE | re.DOTALL)
    value = re.sub(r"<ref[^>]*/>", "", value, flags=re.IGNORECASE)
    value = re.sub(r"\[\[[^\]|]+\|([^\]]+)\]\]", r"\1", value)
    value = re.sub(r"\[\[([^\]]+)\]\]", r"\1", value)

    years = re.findall(r"\b(1[89]\d{2}|2\d{3}|3[0-3]\d{2})\b", value)
    if not years:
        return None
    return int(years[-1])


def fetch_batch(titles):
    params = {
        "action": "query",
        "prop": "revisions",
        "rvprop": "content",
        "rvslots": "main",
        "titles": "|".join(titles),
        "redirects": "1",
        "format": "json",
        "formatversion": "2",
    }
    payload = fetch_json(f"{MEMORY_ALPHA_BASE}?{urllib.parse.urlencode(params)}")
    return payload.get("query", {})


def search_title(title: str, series_code: str):
    params = {
        "action": "query",
        "list": "search",
        "srsearch": title,
        "srlimit": "10",
        "format": "json",
        "formatversion": "2",
    }
    payload = fetch_json(f"{MEMORY_ALPHA_BASE}?{urllib.parse.urlencode(params)}")
    results = payload.get("query", {}).get("search", [])

    preferred = [result["title"] for result in results
                 if "(episode)" in result["title"] and f"({series_code})" in result["title"]]
    if preferred:
        return preferred[0]

    fallback = [result["title"] for result in results if "(episode)" in result["title"]]
    return fallback[0] if fallback else None


def _content_for_page(page):
    if not page or page.get("missing") or not page.get("revisions"):
        return None
    content = page["revisions"][0].get("slots", {}).get("main", {}).get("content", "")
    return content if "sidebar episode" in content.lower() else None


def fetch_details(rows):
    """Return {episode_code: {"description": ..., "stardate": ...}}."""
    contents = {}
    candidates = [f"{row['title']} (episode)" for row in rows]

    for start in range(0, len(candidates), BATCH_SIZE):
        batch = candidates[start:start + BATCH_SIZE]
        query = fetch_batch(batch)
        pages = {page["title"]: page for page in query.get("pages", [])}
        redirects = {redirect["from"]: redirect["to"]
                     for redirect in query.get("redirects", [])}

        for candidate in batch:
            resolved = redirects.get(candidate, candidate)
            content = _content_for_page(pages.get(resolved))
            if content:
                contents[candidate] = content

        print(f"Memory Alpha: {min(start + BATCH_SIZE, len(candidates))}/"
              f"{len(candidates)} episode pages", file=sys.stderr)

    missing_rows = [row for row in rows
                    if f"{row['title']} (episode)" not in contents]

    # A few Memory Alpha titles differ in capitalization.
    case_candidates = {}
    for row in missing_rows:
        title = f"{row['title'].title()} (episode)"
        if title not in candidates:
            case_candidates[row["code"]] = title

    if case_candidates:
        titles = list(dict.fromkeys(case_candidates.values()))
        query = fetch_batch(titles)
        pages = {page["title"]: page for page in query.get("pages", [])}
        redirects = {redirect["from"]: redirect["to"]
                     for redirect in query.get("redirects", [])}
        for row in missing_rows:
            title = case_candidates.get(row["code"])
            if not title:
                continue
            resolved = redirects.get(title, title)
            content = _content_for_page(pages.get(resolved))
            if content:
                contents[f"{row['title']} (episode)"] = content

    # Ambiguous titles such as "Anomaly" live under names like
    # "Anomaly (ENT) (episode)" and need a search.
    for row in missing_rows:
        key = f"{row['title']} (episode)"
        if key in contents:
            continue

        resolved_title = search_title(row["title"], row["code"].split()[0])
        if not resolved_title:
            continue

        query = fetch_batch([resolved_title])
        pages = {page["title"]: page for page in query.get("pages", [])}
        redirects = {redirect["from"]: redirect["to"]
                     for redirect in query.get("redirects", [])}
        resolved = redirects.get(resolved_title, resolved_title)
        content = _content_for_page(pages.get(resolved))
        if content:
            contents[key] = content

    details = {}
    for row in rows:
        content = contents.get(f"{row['title']} (episode)")
        if content:
            description = extract_description(content)
            stardate = extract_stardate(content)
            year = extract_year(content)
            if description or stardate is not None or year is not None:
                details[row["code"]] = {
                    "description": description,
                    "stardate": stardate,
                    "year": year,
                }
    return details


def fetch_stardates(rows):
    """Return {episode_code: stardate} for rows whose page has one."""
    details = fetch_details(rows)
    return {code: detail["stardate"] for code, detail in details.items()
            if detail.get("stardate") is not None}


def fetch_metadata(rows):
    """Return {episode_code: {"stardate": ..., "year": ...}}."""
    details = fetch_details(rows)
    return {code: {
                "stardate": detail.get("stardate"),
                "year": detail.get("year"),
            } for code, detail in details.items()}
