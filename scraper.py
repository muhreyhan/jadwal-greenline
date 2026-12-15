#!/usr/bin/env python3
"""Scraper jadwal KRL Commuter Line Stasiun Serpong (SRP) & Jurangmangu (JMG).

Mengambil data jadwal keberangkatan dari API resmi KAI Commuter
dan menyimpannya ke format JSON terstruktur untuk aplikasi Android & widget.
"""

from __future__ import annotations

import argparse
from datetime import datetime, timedelta, timezone
import json
import os
from pathlib import Path
import re
import sys
import tempfile
from typing import Any

import requests

WIB = timezone(timedelta(hours=7))
STATION_CODE = "SRP"
STATION_NAME = "SERPONG"
SCHEMA_VERSION = 1

STATIONS = [
    ("SRP", "SERPONG", 40),
    ("JMG", "JURANGMANGU", 28),
]

KRL_SCHEDULE_API = "https://api-partner.krl.co.id/krlweb/v1/schedule"
DEFAULT_OUTPUT = Path("data/jadwal_serpong.json")

TANAH_ABANG_DESTINATIONS = {
    "TANAH ABANG",
    "THB",
    "PALMERAH",
    "KEBAYORAN",
    "PONDOK RANJI",
    "JURANGMANGU",
    "SUDIMARA",
    "RAWA BUNTU",
}

RANGKASBITUNG_DESTINATIONS = {
    "RANGKASBITUNG",
    "RK",
    "TIGARAKSA",
    "TGS",
    "PARUNG PANJANG",
    "PRP",
    "MAJA",
    "MJ",
    "CILEJIT",
    "DARU",
    "TENJO",
    "CISAUK",
    "CICAYUR",
    "CITERAS",
}

TIME_PATTERN = re.compile(r"^\d{2}:\d{2}$")


def classify_direction(destination: str, route_name: str = "") -> str | None:
    """Klasifikasikan arah kereta Green Line."""
    dest_upper = destination.strip().upper()
    route_upper = route_name.strip().upper()

    if any(key in dest_upper for key in TANAH_ABANG_DESTINATIONS):
        return "TANAH_ABANG"
    if any(key in dest_upper for key in RANGKASBITUNG_DESTINATIONS):
        return "RANGKASBITUNG"

    if "TANAH ABANG" in route_upper or "THB" in route_upper:
        return "TANAH_ABANG"
    if any(k in route_upper for k in ("RANGKAS", "PARUNG", "TIGARAKSA", "MAJA")):
        return "RANGKASBITUNG"

    return None


def detect_starts_from_serpong(item: dict[str, Any], station_code: str, direction: str) -> bool:
    """Deteksi apakah kereta berangkat awal (start) dari Stasiun Serpong."""
    if isinstance(item.get("starts_from_serpong"), bool):
        return item["starts_from_serpong"]
    route_name = str(item.get("ka_name") or item.get("route_name") or "").upper()
    origin = str(item.get("origin") or "").upper()
    if "SERPONG-" in route_name or origin == "SERPONG":
        return True
    if station_code == "SRP" and direction == "TANAH_ABANG" and "SERPONG" in route_name:
        return True
    return False


def normalize_time(raw_time: str) -> str | None:
    """Normalisasi string waktu (HH:MM:SS atau HH:MM) menjadi HH:MM."""
    cleaned = raw_time.strip()
    if len(cleaned) >= 5 and cleaned[2] == ":":
        hh_mm = cleaned[:5]
        if TIME_PATTERN.match(hh_mm):
            hour, minute = int(hh_mm[:2]), int(hh_mm[3:5])
            if 0 <= hour <= 23 and 0 <= minute <= 59:
                return hh_mm
    return None


def fetch_krl_schedules(station_code: str, timeout: int = 20) -> list[dict[str, Any]]:
    """Ambil jadwal mentah dari endpoint API KAI Commuter untuk satu stasiun."""
    headers = {
        "User-Agent": (
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 "
            "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        ),
        "Accept": "application/json",
    }
    params = {
        "stationid": station_code,
        "timefrom": "00:00",
        "timeto": "24:00",
    }
    response = requests.get(
        KRL_SCHEDULE_API,
        params=params,
        headers=headers,
        timeout=timeout,
    )
    response.raise_for_status()
    payload = response.json()

    if isinstance(payload, dict):
        data = payload.get("data", [])
    elif isinstance(payload, list):
        data = payload
    else:
        raise ValueError(f"Format respons API KRL tidak dikenali untuk {station_code}.")

    if not isinstance(data, list) or not data:
        raise ValueError(f"Data jadwal dari API KRL kosong untuk {station_code}.")

    return data


def transform_records(
    raw_records: list[dict[str, Any]],
    station_code: str,
) -> list[dict[str, Any]]:
    """Konversi record mentah API ke skema jadwal_serpong.json."""
    seen: set[tuple[str, str, str]] = set()
    schedules: list[dict[str, Any]] = []

    for item in raw_records:
        train_id = str(item.get("train_id") or item.get("ka_no") or "").strip()
        destination = str(item.get("dest") or item.get("destination") or "").strip().upper()
        route_name = str(item.get("ka_name") or item.get("route_name") or "").strip()
        raw_time = str(item.get("time_est") or item.get("departure_time") or "").strip()

        departure_time = normalize_time(raw_time)
        direction = classify_direction(destination, route_name)

        if not train_id or not destination or not departure_time or not direction:
            continue

        key = (train_id, direction, departure_time)
        if key in seen:
            continue
        seen.add(key)

        days = item.get("days")
        if not isinstance(days, list) or not days:
            days = ["weekday", "weekend"]

        schedules.append(
            {
                "train_id": train_id,
                "direction": direction,
                "destination": destination,
                "departure_time": departure_time,
                "days": days,
                "starts_from_serpong": detect_starts_from_serpong(item, station_code, direction),
            }
        )

    schedules.sort(key=lambda row: (row["departure_time"], row["train_id"]))
    return schedules


def validate_schedule_list(schedules: Any, context_label: str) -> None:
    """Validasi daftar jadwal keberangkatan."""
    if not isinstance(schedules, list) or not schedules:
        raise ValueError(f"Daftar schedules kosong pada {context_label}.")

    for idx, item in enumerate(schedules):
        if item.get("direction") not in {"TANAH_ABANG", "RANGKASBITUNG"}:
            raise ValueError(f"Direction tidak valid pada {context_label}[{idx}].")
        if not TIME_PATTERN.match(str(item.get("departure_time", ""))):
            raise ValueError(f"Format departure_time tidak valid pada {context_label}[{idx}].")
        if not item.get("train_id") or not item.get("destination"):
            raise ValueError(f"train_id/destination kosong pada {context_label}[{idx}].")
        days = item.get("days")
        if not isinstance(days, list) or not set(days).issubset({"weekday", "weekend"}) or not days:
            raise ValueError(f"days tidak valid pada {context_label}[{idx}].")


def validate_document(doc: dict[str, Any]) -> None:
    """Validasi skema dokumen JSON sebelum disimpan."""
    if doc.get("schema_version") != SCHEMA_VERSION:
        raise ValueError("schema_version tidak valid.")
    if doc.get("station_code") != STATION_CODE:
        raise ValueError("station_code harus SRP.")
    if not doc.get("last_updated"):
        raise ValueError("last_updated kosong.")

    validate_schedule_list(doc.get("schedules"), "schedules")

    stations = doc.get("stations")
    if stations is not None:
        if not isinstance(stations, list) or not stations:
            raise ValueError("stations harus berupa list tidak kosong.")
        for st in stations:
            code = st.get("station_code")
            if not code or not st.get("station_name"):
                raise ValueError("station_code/station_name kosong pada stations.")
            validate_schedule_list(st.get("schedules"), f"stations[{code}]")


def write_json_atomic(output_path: Path, doc: dict[str, Any]) -> None:
    """Tulis JSON secara atomik agar file target tidak korup saat gagal di tengah."""
    output_path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp_name = tempfile.mkstemp(
        prefix=f".{output_path.name}.",
        suffix=".tmp",
        dir=str(output_path.parent),
    )
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as handle:
            json.dump(doc, handle, indent=2, ensure_ascii=False)
            handle.write("\n")
        os.replace(tmp_name, output_path)
    except Exception:
        if os.path.exists(tmp_name):
            os.unlink(tmp_name)
        raise


def build_document(station_groups: list[dict[str, Any]]) -> dict[str, Any]:
    """Bangun dokumen JSON lengkap dengan timestamp WIB."""
    now_wib = datetime.now(WIB).replace(microsecond=0).isoformat()
    serpong_schedules = next(
        (g["schedules"] for g in station_groups if g["station_code"] == STATION_CODE),
        station_groups[0]["schedules"],
    )
    return {
        "schema_version": SCHEMA_VERSION,
        "station_code": STATION_CODE,
        "station_name": STATION_NAME,
        "last_updated": now_wib,
        "schedules": serpong_schedules,
        "stations": station_groups,
    }


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Scraper jadwal KRL Stasiun Serpong (SRP) & Jurangmangu (JMG) ke JSON."
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=DEFAULT_OUTPUT,
        help="Path file JSON output (default: data/jadwal_serpong.json)",
    )
    parser.add_argument(
        "--validate-only",
        action="store_true",
        help="Hanya validasi file JSON yang sudah ada tanpa scraping.",
    )
    args = parser.parse_args()

    if args.validate_only:
        with args.output.open("r", encoding="utf-8") as handle:
            existing = json.load(handle)
        validate_document(existing)
        station_count = len(existing.get("stations", []))
        print(
            f"Validasi sukses: {args.output} "
            f"({len(existing['schedules'])} jadwal utama, {station_count} stasiun)"
        )
        return 0

    station_groups: list[dict[str, Any]] = []
    for code, name, travel_min in STATIONS:
        raw_records = fetch_krl_schedules(code)
        schedules = transform_records(raw_records, code)
        station_groups.append(
            {
                "station_code": code,
                "station_name": name,
                "travel_to_tanah_abang_minutes": travel_min,
                "schedules": schedules,
            }
        )

    doc = build_document(station_groups)
    validate_document(doc)

    if args.output.exists():
        try:
            with args.output.open("r", encoding="utf-8") as handle:
                old_doc = json.load(handle)
            if old_doc.get("stations") == doc["stations"]:
                print("Tidak ada perubahan jadwal. File tidak diubah.")
                return 0
        except (OSError, json.JSONDecodeError):
            pass

    write_json_atomic(args.output, doc)
    print(f"Berhasil memperbarui {args.output} untuk {len(station_groups)} stasiun.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
