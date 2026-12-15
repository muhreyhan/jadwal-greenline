#!/usr/bin/env python3
"""Bangun data/jadwal_serpong.json (schema v2) dari GTFS Gapeka KRL Jabodetabek.

Sumber: feed GTFS "KRL Jabodetabek" hasil olah GAPEKA 2026 (KP DJKA 116/2026, berlaku 1 Desember 2026).
Hanya memakai pustaka standar Python. Contoh:

    python scripts/build_schedule.py --gtfs krl-jabodetabek.zip
    python scripts/build_schedule.py --gtfs https://.../krl-jabodetabek.zip
    python scripts/build_schedule.py --validate-only

Format v2 (ringkas, satu kereta per baris):
    ["<no KA>", "<TA|RK>", "<stasiun asal>", "<stasiun terakhir>", "HH:MM"]
TA = menuju Tanah Abang, RK = menuju Rangkasbitung. Kereta berlaku setiap hari (GAPEKA tidak
membedakan hari kerja/akhir pekan). HH:MM = jam berangkat di stasiun tersebut (untuk kereta yang
berakhir di stasiun itu: jam tiba).
"""

from __future__ import annotations

import argparse
import csv
import io
import json
import re
import statistics
import sys
import tempfile
import urllib.request
import zipfile
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Any

WIB = timezone(timedelta(hours=7))
SCHEMA_VERSION = 2
ROUTE_ID = "RANGKASBITUNG"
SKIP_SERVICES = {"GJ26_FAKULTATIF"}  # KA fakultatif: tidak dijamin berjalan
MAX_DOWNLOAD_BYTES = 50 * 1024 * 1024
DEFAULT_OUTPUT = Path("data/jadwal_serpong.json")
APP_ASSET = Path("android/app/src/main/assets/jadwal_serpong.json")
TIME_RE = re.compile(r"^\d{2}:\d{2}$")

# Urutan stasiun lintas Rangkasbitung (kode GTFS), dari Tanah Abang ke Rangkasbitung.
LINE_GTFS = [
    "THB", "PLM", "KBY", "PDJ", "JMU", "SDM", "RU", "SRP", "CSK", "CC",
    "JTK", "PRP", "CJT", "DAR", "TEJ", "TGS", "CKY", "MJ", "CTR", "RK",
]
# Kode GTFS -> kode yang dipakai aplikasi.
CODE_MAP = {"JMU": "JMG", "RU": "RWB", "CC": "CCY"}
LINE_APP = [CODE_MAP.get(c, c) for c in LINE_GTFS]
# Stasiun rumah yang disediakan aplikasi: (kode aplikasi, nama).
HOME_STATIONS = [("SRP", "SERPONG"), ("JMG", "JURANGMANGU")]


def to_app(code: str) -> str:
    return CODE_MAP.get(code, code)


def minutes(raw: str) -> int:
    """HH:MM[:SS] -> menit sejak 00:00 (boleh >= 24:00 sesuai konvensi GTFS)."""
    hh, mm = raw.strip().split(":")[:2]
    return int(hh) * 60 + int(mm)


def hhmm(total: int) -> str:
    return f"{total // 60:02d}:{total % 60:02d}"


def open_gtfs(source: str) -> zipfile.ZipFile:
    if source.startswith(("http://", "https://")):
        req = urllib.request.Request(source, headers={"User-Agent": "jadwal-builder/1.0"})
        with urllib.request.urlopen(req, timeout=60) as resp:  # noqa: S310 (URL dari operator)
            data = resp.read(MAX_DOWNLOAD_BYTES + 1)
        if len(data) > MAX_DOWNLOAD_BYTES:
            raise ValueError("Berkas GTFS terlalu besar.")
        return zipfile.ZipFile(io.BytesIO(data))
    return zipfile.ZipFile(source)


def read_csv(zf: zipfile.ZipFile, name: str) -> list[dict[str, str]]:
    with zf.open(name) as raw:
        return list(csv.DictReader(io.TextIOWrapper(raw, encoding="utf-8-sig")))


def load_trips(zf: zipfile.ZipFile) -> tuple[list[dict[str, Any]], dict[str, Any]]:
    """Kembalikan daftar perjalanan (hanya stasiun lintas) dan metadata feed."""
    trips = {
        t["trip_id"]: t
        for t in read_csv(zf, "trips.txt")
        if t["route_id"] == ROUTE_ID and t["service_id"] not in SKIP_SERVICES
    }
    skipped_optional = sum(
        1 for t in read_csv(zf, "trips.txt")
        if t["route_id"] == ROUTE_ID and t["service_id"] in SKIP_SERVICES
    )
    by_trip: dict[str, list[dict[str, str]]] = {}
    for row in read_csv(zf, "stop_times.txt"):
        if row["trip_id"] in trips:
            by_trip.setdefault(row["trip_id"], []).append(row)

    line = set(LINE_GTFS)
    result: list[dict[str, Any]] = []
    broken = 0
    for trip_id, rows in by_trip.items():
        rows.sort(key=lambda r: int(r["stop_sequence"]))
        stops = [
            (to_app(r["stop_id"]), minutes(r["arrival_time"]), minutes(r["departure_time"]))
            for r in rows
            if r["stop_id"] in line
        ]
        idx = [LINE_APP.index(s[0]) for s in stops]
        if len(stops) < 2 or not (
            all(b > a for a, b in zip(idx, idx[1:])) or all(b < a for a, b in zip(idx, idx[1:]))
        ):
            broken += 1
            continue
        result.append(
            {
                "train_id": trips[trip_id]["trip_short_name"].strip(),
                "direction": "TA" if idx[0] > idx[-1] else "RK",
                "origin": stops[0][0],
                "terminus": stops[-1][0],
                "stops": stops,  # (kode, tiba, berangkat)
            }
        )

    calendar = read_csv(zf, "calendar.txt")
    start = min((c["start_date"] for c in calendar), default="")
    end = max((c["end_date"] for c in calendar), default="")
    feed = read_csv(zf, "feed_info.txt")[0] if "feed_info.txt" in zf.namelist() else {}
    meta = {
        "valid_from": f"{start[:4]}-{start[4:6]}-{start[6:]}" if start else None,
        "valid_to": f"{end[:4]}-{end[4:6]}-{end[6:]}" if end else None,
        "feed_publisher": feed.get("feed_publisher_name", ""),
        "feed_version": feed.get("feed_version", ""),
        "skipped_optional": skipped_optional,
        "skipped_broken": broken,
    }
    return result, meta


def station_trains(trips: list[dict[str, Any]], code: str) -> tuple[list[list[str]], int]:
    rows: list[list[str]] = []
    after_midnight = 0
    seen: set[tuple[str, str]] = set()
    for trip in trips:
        stop = next((s for s in trip["stops"] if s[0] == code), None)
        if stop is None:
            continue
        # Kereta yang berakhir di stasiun ini: pakai jam tiba (dibutuhkan untuk perjalanan pulang).
        t = stop[1] if trip["terminus"] == code else stop[2]
        if t >= 24 * 60:
            after_midnight += 1
            continue
        key = (trip["train_id"], hhmm(t))
        if key in seen:
            continue
        seen.add(key)
        rows.append([trip["train_id"], trip["direction"], trip["origin"], trip["terminus"], hhmm(t)])
    rows.sort(key=lambda r: (r[4], r[0]))
    return rows, after_midnight


def travel_to_tanah_abang(trips: list[dict[str, Any]], code: str) -> int:
    diffs = []
    for trip in trips:
        times = {s[0]: s[2] for s in trip["stops"]}
        if "THB" in times and code in times:
            diffs.append(abs(times[code] - times["THB"]))
    if not diffs:
        raise ValueError(f"Tidak ada perjalanan yang melewati THB dan {code}.")
    return round(statistics.median(diffs))


def line_offsets(trips: list[dict[str, Any]]) -> dict[str, int]:
    """Median menit dari Tanah Abang untuk tiap stasiun lintas (bahan GreenLineRoute di aplikasi)."""
    offsets: dict[str, int] = {}
    for code in LINE_APP:
        diffs = []
        for trip in trips:
            times = {s[0]: s[2] for s in trip["stops"]}
            if "THB" in times and code in times:
                diffs.append(abs(times[code] - times["THB"]))
        if diffs:
            offsets[code] = round(statistics.median(diffs))
    return offsets


def build_document(zf: zipfile.ZipFile, source_label: str) -> tuple[dict[str, Any], dict[str, Any]]:
    trips, meta = load_trips(zf)
    stations = []
    late_total = 0
    for code, name in HOME_STATIONS:
        rows, late = station_trains(trips, code)
        late_total += late
        stations.append(
            {
                "station_code": code,
                "station_name": name,
                "travel_to_tanah_abang_minutes": travel_to_tanah_abang(trips, code),
                "trains": rows,
            }
        )
    meta["after_midnight_dropped"] = late_total
    meta["offsets"] = line_offsets(trips)
    doc = {
        "schema_version": SCHEMA_VERSION,
        "last_updated": datetime.now(WIB).replace(microsecond=0).isoformat(),
        "valid_from": meta["valid_from"],
        "source": f"{meta['feed_publisher'] or 'GAPEKA KRL Jabodetabek'} [{source_label}]",
        "stations": stations,
    }
    validate_document(doc)
    return doc, meta


def validate_document(doc: dict[str, Any]) -> None:
    if doc.get("schema_version") != SCHEMA_VERSION:
        raise ValueError("schema_version harus 2.")
    datetime.fromisoformat(doc["last_updated"])
    stations = doc.get("stations")
    if not isinstance(stations, list) or not stations:
        raise ValueError("stations kosong.")
    if stations[0].get("station_code") != "SRP":
        raise ValueError("Stasiun pertama harus SRP.")
    for st in stations:
        code = st.get("station_code")
        if not code or not st.get("station_name"):
            raise ValueError("station_code/station_name kosong.")
        trains = st.get("trains")
        if not isinstance(trains, list) or not trains:
            raise ValueError(f"trains kosong pada {code}.")
        for i, row in enumerate(trains):
            if len(row) < 5 or not all(isinstance(x, str) and x for x in row[:5]):
                raise ValueError(f"Baris tidak valid pada {code}[{i}].")
            train_id, direction, origin, terminus, time = row[:5]
            if direction not in ("TA", "RK"):
                raise ValueError(f"Arah tidak valid pada {code}[{i}].")
            if origin not in LINE_APP or terminus not in LINE_APP:
                raise ValueError(f"Kode stasiun asing pada {code}[{i}]: {origin}/{terminus}.")
            if not TIME_RE.match(time) or int(time[:2]) > 23 or int(time[3:]) > 59:
                raise ValueError(f"Jam tidak valid pada {code}[{i}].")


def render(doc: dict[str, Any]) -> str:
    """JSON dengan satu kereta per baris agar ringkas namun tetap mudah dibaca/diff."""
    def j(v: Any) -> str:
        return json.dumps(v, ensure_ascii=False)

    lines = ["{"]
    for key in ("schema_version", "last_updated", "valid_from", "source"):
        lines.append(f"  {j(key)}: {j(doc[key])},")
    lines.append('  "stations": [')
    for si, st in enumerate(doc["stations"]):
        lines.append("    {")
        lines.append(f'      "station_code": {j(st["station_code"])},')
        lines.append(f'      "station_name": {j(st["station_name"])},')
        lines.append(f'      "travel_to_tanah_abang_minutes": {st["travel_to_tanah_abang_minutes"]},')
        lines.append('      "trains": [')
        for ti, row in enumerate(st["trains"]):
            comma = "," if ti < len(st["trains"]) - 1 else ""
            lines.append(f"        {json.dumps(row, ensure_ascii=False)}{comma}")
        lines.append("      ]")
        lines.append("    }" + ("," if si < len(doc["stations"]) - 1 else ""))
    lines.append("  ]")
    lines.append("}")
    return "\n".join(lines) + "\n"


def write_atomic(path: Path, text: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile("w", encoding="utf-8", dir=path.parent, delete=False, suffix=".tmp") as fh:
        fh.write(text)
        tmp = Path(fh.name)
    tmp.replace(path)


def main() -> int:
    ap = argparse.ArgumentParser(description="Bangun jadwal_serpong.json dari GTFS Gapeka KRL.")
    ap.add_argument("--gtfs", help="Path/URL zip GTFS KRL Jabodetabek.")
    ap.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    ap.add_argument("--also-write", type=Path, nargs="*", default=[APP_ASSET],
                    help="Salin ke lokasi lain (default: aset aplikasi Android).")
    ap.add_argument("--validate-only", action="store_true")
    ap.add_argument("--print-offsets", action="store_true", help="Cetak menit dari Tanah Abang per stasiun.")
    args = ap.parse_args()

    if args.validate_only:
        validate_document(json.loads(args.output.read_text(encoding="utf-8")))
        print(f"Validasi sukses: {args.output}")
        return 0
    if not args.gtfs:
        ap.error("--gtfs wajib diisi.")

    with open_gtfs(args.gtfs) as zf:
        doc, meta = build_document(zf, Path(args.gtfs).name if "://" not in args.gtfs else args.gtfs)

    if args.print_offsets:
        print(json.dumps(meta["offsets"], indent=1))
    if args.output.exists():
        try:
            old = json.loads(args.output.read_text(encoding="utf-8"))
            if old.get("stations") == doc["stations"]:
                print("Tidak ada perubahan jadwal. File tidak diubah.")
                return 0
        except (OSError, json.JSONDecodeError):
            pass
    text = render(doc)
    write_atomic(args.output, text)
    for extra in args.also_write:
        if extra.parent.exists():
            write_atomic(extra, text)
    counts = ", ".join(f"{s['station_code']}={len(s['trains'])}" for s in doc["stations"])
    print(
        f"Berhasil menulis {args.output} ({len(text)} byte; kereta: {counts}). "
        f"Berlaku mulai {meta['valid_from']}. Dikecualikan: {meta['skipped_optional']} fakultatif, "
        f"{meta['skipped_broken']} rusak, {meta['after_midnight_dropped']} lewat tengah malam."
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
