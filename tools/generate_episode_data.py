#!/usr/bin/env python3
"""Generate app/src/main/assets/episodes.json.

The original app downloaded its catalogue from the (now defunct) AppGlu
backend. This script builds an equivalent, self-contained catalogue from public
sources:

* STAPI (https://stapi.co) for the classic series, season/episode numbers and
  stardates.
* TVMaze (https://www.tvmaze.com/api) for the complete newer-series episode
  lists, images, and as a description fallback.
* Memory Alpha (https://memory-alpha.fandom.com) for the long episode
  descriptions that the original app used, plus newer-series stardates.

The generated file is committed so the app works without network access.
Re-run this script only when you want to refresh the catalogue.

Usage:
    python3 tools/generate_episode_data.py
"""

from __future__ import annotations

import argparse
import datetime as dt
import html
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

from memory_alpha import fetch_details

STAPI_BASE = "https://stapi.co/api/v1/rest"
TVMAZE_BASE = "https://api.tvmaze.com"

# The original 2013 app covered these series. STAPI still has good data for
# them, so their episode lists are based on STAPI.
CLASSIC_SERIES = [
    ("TOS", "Star Trek: The Original Series", 490),
    ("TAS", "Star Trek: The Animated Series", 3513),
    ("TNG", "Star Trek: The Next Generation", 491),
    ("DS9", "Star Trek: Deep Space Nine", 493),
    ("VOY", "Star Trek: Voyager", 492),
    ("ENT", "Star Trek: Enterprise", 714),
]

# Newer series. STAPI stopped updating these around 2022 (and has no Starfleet
# Academy episodes at all), so TVMaze is authoritative for their episode lists.
NEW_SERIES = [
    ("DIS", "Star Trek: Discovery", 7480),
    ("PIC", "Star Trek: Picard", 42193),
    ("LD", "Star Trek: Lower Decks", 39323),
    ("PRO", "Star Trek: Prodigy", 49333),
    ("SNW", "Star Trek: Strange New Worlds", 48090),
    ("SA", "Star Trek: Starfleet Academy", 60302),
]

ALL_SERIES = CLASSIC_SERIES + NEW_SERIES
NEW_SERIES_CODES = {abbreviation for abbreviation, _, _ in NEW_SERIES}

USER_AGENT = "TrekEpisodeGuideDataBuilder/1.0"
OUTPUT = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "episodes.json"


def fetch_json(url: str, data: bytes | None = None):
    request = urllib.request.Request(url, data=data, headers={"User-Agent": USER_AGENT})
    if data is not None:
        request.add_header("Content-Type", "application/x-www-form-urlencoded")

    last_error = None
    for attempt in range(4):
        try:
            with urllib.request.urlopen(request, timeout=45) as response:
                return json.loads(response.read().decode("utf-8"))
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as error:
            last_error = error
            time.sleep(1 + attempt * 2)
    raise RuntimeError(f"Could not fetch {url}: {last_error}")


def fetch_stapi_episodes():
    episodes = []
    page = 0
    while True:
        query = urllib.parse.urlencode({"pageNumber": page, "pageSize": 50})
        payload = fetch_json(f"{STAPI_BASE}/episode/search?{query}")
        page_episodes = payload["episodes"]
        episodes.extend(page_episodes)
        page_info = payload["page"]
        print(f"STAPI: page {page + 1}/{page_info['totalPages']} "
              f"({len(episodes)}/{page_info['totalElements']} episodes)", file=sys.stderr)
        if page_info["lastPage"] or not page_episodes:
            break
        page += 1
    return episodes


def fetch_tvmaze_episodes(show_id: int):
    return fetch_json(f"{TVMAZE_BASE}/shows/{show_id}/episodes")


def strip_html(value: str | None) -> str:
    if not value:
        return ""
    text = re.sub(r"<[^>]+>", " ", value)
    text = html.unescape(text)
    return re.sub(r"\s+", " ", text).strip()


def sort_title(title: str) -> str:
    title = title.strip()
    match = re.match(r"^(The|A|An)\s+(.+)$", title, re.IGNORECASE)
    if match:
        title = f"{match.group(2)}, {match.group(1)}"
    # The list groups by the first character. Ignore leading punctuation such
    # as quotation marks so those episodes are not lost from the index.
    while title and not title[0].isalnum():
        title = title[1:]
    return title


def format_stardate(value) -> tuple[float | None, str, str]:
    if value is None:
        return None, "", "UNKNOWN"

    try:
        stardate = float(value)
    except (TypeError, ValueError):
        return None, "", "UNKNOWN"

    if stardate <= 0:
        return None, "", "UNKNOWN"

    if stardate < 1000:
        section = "22ND CENTURY"
    elif stardate < 10000:
        section = "23RD CENTURY"
    elif stardate < 100000:
        section = "24TH CENTURY"
    else:
        section = "32ND CENTURY"

    if stardate.is_integer():
        display = str(int(stardate))
    else:
        display = f"{stardate:.1f}".rstrip("0").rstrip(".")
    return stardate, display, section


def format_airdate(value: str | None) -> tuple[str, str, str, int]:
    if not value:
        return "", "", "UNKNOWN", 0

    try:
        date = dt.datetime.strptime(value, "%Y-%m-%d").replace(tzinfo=dt.timezone.utc)
    except ValueError:
        return value, value, "UNKNOWN", 0

    display = f"{date.strftime('%b')} {date.day}, {date.year}"
    epoch_milliseconds = int(date.timestamp() * 1000)
    return value, display, str(date.year), epoch_milliseconds


def normalize_title(title: str) -> str:
    return re.sub(r"[^a-z0-9]+", "", title.lower())


def build_tvmaze_index(show_id: int):
    episodes = fetch_tvmaze_episodes(show_id)
    by_number = {}
    by_title = {}
    for episode in episodes:
        season = episode.get("season")
        number = episode.get("number")
        if season is not None and number is not None:
            by_number[(season, number)] = episode
        if episode.get("name"):
            by_title[normalize_title(episode["name"])] = episode
    return episodes, by_number, by_title


def tvmaze_image(episode) -> str | None:
    image = (episode or {}).get("image") or {}
    return image.get("original") or image.get("medium")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, default=OUTPUT)
    args = parser.parse_args()

    stapi_episodes = fetch_stapi_episodes()

    classic_by_title = {title.lower(): abbreviation for abbreviation, title, _ in CLASSIC_SERIES}

    tvmaze_indexes = {}
    tvmaze_lists = {}
    for abbreviation, title, show_id in ALL_SERIES:
        print(f"TVMaze: {title}", file=sys.stderr)
        episodes, by_number, by_title = build_tvmaze_index(show_id)
        tvmaze_indexes[abbreviation] = (by_number, by_title)
        tvmaze_lists[abbreviation] = episodes

    rows = []

    # Classic series: STAPI is still the better source for their stardates and
    # for TOS' production-order episode numbering.
    for episode in stapi_episodes:
        series = episode.get("series") or {}
        abbreviation = classic_by_title.get((series.get("title") or "").lower())
        if abbreviation is None:
            continue

        season = episode.get("seasonNumber")
        number = episode.get("episodeNumber")
        title = (episode.get("title") or "").strip()
        if season is None or number is None or not title:
            continue

        by_number, by_title = tvmaze_indexes[abbreviation]
        # STAPI and TVMaze disagree about the episode order for some of the
        # older series (notably TOS, where STAPI uses production order). Match
        # by title first and only fall back to season/number.
        tvmaze_episode = by_title.get(normalize_title(title)) or by_number.get((season, number))

        description = strip_html((tvmaze_episode or {}).get("summary"))
        image = tvmaze_image(tvmaze_episode)

        stardate = episode.get("stardateFrom")
        if stardate is None:
            stardate = episode.get("stardateTo")
        stardate_value, stardate_display, stardate_section = format_stardate(stardate)

        airdate_value, airdate_display, airdate_section, airdate_sort = format_airdate(
            episode.get("usAirDate")
        )

        rows.append({
            "series": abbreviation,
            "season": int(season),
            "episode": int(number),
            "code": f"{abbreviation} {int(season):02d} {int(number):02d}",
            "title": title,
            "titleSort": sort_title(title),
            "stardate": stardate_value,
            "stardateDisplay": stardate_display,
            "stardateSection": stardate_section,
            "airdate": airdate_value,
            "airdateDisplay": airdate_display,
            "airdateSection": airdate_section,
            "airdateSort": airdate_sort,
            "description": description or "No description available.",
            "images": [image] if image else [],
        })

    # Newer series: use TVMaze's complete episode lists. Memory Alpha supplies
    # descriptions and stardates later in the pipeline.
    for abbreviation, title, show_id in NEW_SERIES:
        for episode in tvmaze_lists[abbreviation]:
            season = episode.get("season")
            number = episode.get("number")
            episode_title = (episode.get("name") or "").strip()
            if season is None or number is None or season <= 0 or not episode_title:
                continue

            description = strip_html(episode.get("summary"))
            image = tvmaze_image(episode)
            airdate_value, airdate_display, airdate_section, airdate_sort = format_airdate(
                episode.get("airdate")
            )

            rows.append({
                "series": abbreviation,
                "season": int(season),
                "episode": int(number),
                "code": f"{abbreviation} {int(season):02d} {int(number):02d}",
                "title": episode_title,
                "titleSort": sort_title(episode_title),
                "stardate": None,
                "stardateDisplay": "",
                "stardateSection": "UNKNOWN",
                "airdate": airdate_value,
                "airdateDisplay": airdate_display,
                "airdateSection": airdate_section,
                "airdateSort": airdate_sort,
                "description": description or "No description available.",
                "images": [image] if image else [],
            })

    try:
        memory_alpha_details = fetch_details(rows)
    except Exception as error:
        print(f"Memory Alpha details unavailable, falling back to TVMaze: {error}",
              file=sys.stderr)
        memory_alpha_details = {}

    replaced_descriptions = 0
    for row in rows:
        details = memory_alpha_details.get(row["code"])
        if not details:
            continue

        description = details.get("description")
        if description and (len(description) >= 200 or len(description) > len(row["description"])):
            row["description"] = description
            replaced_descriptions += 1

        if row["series"] in NEW_SERIES_CODES and details.get("stardate") is not None:
            stardate_value, stardate_display, stardate_section = format_stardate(
                details["stardate"]
            )
            row["stardate"] = stardate_value
            row["stardateDisplay"] = stardate_display
            row["stardateSection"] = stardate_section

    series_order = {abbreviation: index for index, (abbreviation, _, _) in enumerate(ALL_SERIES)}
    rows.sort(key=lambda row: (series_order[row["series"]], row["season"], row["episode"]))

    for index, row in enumerate(rows, start=1):
        row["id"] = index
        row.pop("series")
        row.pop("season")
        row.pop("episode")

    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("w", encoding="utf-8") as output:
        json.dump(rows, output, ensure_ascii=False, indent=1)
        output.write("\n")

    missing_descriptions = sum(1 for row in rows if row["description"] == "No description available.")
    missing_images = sum(1 for row in rows if not row["images"])
    print(f"Wrote {len(rows)} episodes to {args.output}", file=sys.stderr)
    print(f"Memory Alpha descriptions: {replaced_descriptions}/{len(rows)}", file=sys.stderr)
    print(f"Without description: {missing_descriptions}; without image: {missing_images}", file=sys.stderr)


if __name__ == "__main__":
    main()
