#!/usr/bin/env python3
"""
Script d'ajout automatisé de contenus (films, séries, épisodes, variantes 480p/720p/1080p)
pour le catalogue JSON dynamique de Faso.cinema.
"""

import argparse
import json
import os
import re
import urllib.request
from datetime import datetime, timezone


def slugify(value: str) -> str:
    slug = re.sub(r"[^a-z0-9]+", "_", value.lower()).strip("_")
    return slug[:32] or "media"


def build_variants(url_480: str, url_720: str, url_1080: str, duration_min: int) -> list:
    return [
        {
            "quality": "480p",
            "url": url_480,
            "estimatedSizeMb": max(15, duration_min * 4),
            "format": "MP4",
        },
        {
            "quality": "720p",
            "url": url_720 or url_480,
            "estimatedSizeMb": max(30, duration_min * 9),
            "format": "MP4",
        },
        {
            "quality": "1080p",
            "url": url_1080 or url_720 or url_480,
            "estimatedSizeMb": max(60, duration_min * 18),
            "format": "MP4",
        },
    ]


def push_to_webhook(webhook_url: str, payload: dict) -> None:
    data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(
        webhook_url,
        data=data,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=20) as resp:
        print(f"API HTTP {resp.status}: {resp.read().decode('utf-8', errors='ignore')}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Ajouter un film ou épisode au catalogue Faso.cinema")
    parser.add_argument("--catalog", default="app/src/main/assets/catalog_demo.json", help="Chemin du JSON catalogue")
    parser.add_argument("--title", required=True, help="Titre du film ou de la série")
    parser.add_argument("--synopsis", default="Nouvelle production ajoutée automatiquement.", help="Synopsis")
    parser.add_argument("--section", choices=["FILMS", "SERIES", "MANGA"], default="FILMS")
    parser.add_argument("--category", default="Drame")
    parser.add_argument("--creator", default="Ciné Faso Studios")
    parser.add_argument("--year", type=int, default=2026)
    parser.add_argument("--duration", type=int, default=90, help="Durée en minutes")
    parser.add_argument("--poster", default="https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/Sintel.jpg")
    parser.add_argument("--video-480p", required=True, help="URL .mp4 ou Mux .m3u8 pour 480p")
    parser.add_argument("--video-720p", default="", help="URL .mp4 ou Mux .m3u8 pour 720p")
    parser.add_argument("--video-1080p", default="", help="URL .mp4 ou Mux .m3u8 pour 1080p")
    parser.add_argument("--webhook-url", default="", help="Optionnel: endpoint API/Cloud Function pour publier en ligne")
    args = parser.parse_args()

    variants = build_variants(args.video_480p, args.video_720p, args.video_1080p, args.duration)
    item_id = f"{args.section.lower()}_{slugify(args.title)}"
    new_item = {
        "id": item_id,
        "creatorId": "studio_api_bot",
        "creatorName": args.creator,
        "title": args.title,
        "synopsis": args.synopsis,
        "section": args.section,
        "category": args.category,
        "genres": [args.category],
        "releaseYear": args.year,
        "durationMinutes": args.duration,
        "maturityRating": "+12",
        "posterUrl": args.poster,
        "backdropUrl": args.poster,
        "videoUrl": variants[1]["url"],
        "trailerUrl": variants[0]["url"],
        "rating": 8.7,
        "featured": False,
        "variants": variants,
    }

    if args.webhook_url:
        push_to_webhook(args.webhook_url, new_item)
        return

    if os.path.exists(args.catalog):
        with open(args.catalog, "r", encoding="utf-8") as fh:
            catalog = json.load(fh)
    else:
        catalog = {"catalogVersion": 2, "sourceName": "Faso.cinema Catalogue", "items": []}

    items = [entry for entry in catalog.get("items", []) if entry.get("id") != item_id]
    items.insert(0, new_item)
    catalog["items"] = items
    catalog["updatedAt"] = datetime.now(timezone.utc).isoformat()

    with open(args.catalog, "w", encoding="utf-8") as fh:
        json.dump(catalog, fh, ensure_ascii=False, indent=2)

    print(f"Catalogue mis à jour : « {args.title} » ({item_id}) -> {args.catalog}")


if __name__ == "__main__":
    main()
