#!/usr/bin/env python3
"""Genera lists/tv.json y lists/radio.json, que la app descarga desde GitHub Pages.

Fuente: TELEVISION.md y RADIO.md del repositorio LaQuay/TDTChannels (Apache License 2.0).
Solo usa archivos de ese repositorio, nunca los servicios de tdtchannels.com.

Uso: scripts/build_channel_list.py [carpeta con TELEVISION.md y RADIO.md]
"""
import json
import re
import sys
from http.client import HTTPSConnection
from pathlib import Path

SOURCE_HOST = "raw.githubusercontent.com"
SOURCE_PATH = "/LaQuay/TDTChannels/master/"
OUT = Path(__file__).resolve().parent.parent / "lists"
MIN_CHANNELS = 100  # Por debajo, la fuente ha cambiado de formato: no pisar la lista buena.

LINK = re.compile(r"\[([^\]]+)\]\((\S+?)\)(?=\s|$)")
PLAYABLE = {"m3u8", "aac", "mp3", "stream"}
INTERNATIONAL = {"Internacionales", "Deportivos Int.", "Religiosos"}

# Nombres de la fuente -> nombres que reconoce ChannelMapper.
AMBITS = {
    "C. de Madrid": "Madrid",
    "C. Foral de Navarra": "Navarra",
    "Illes Balears": "Islas Baleares",
    "P. de Asturias": "Asturias",
    "R. de Murcia": "Murcia",
}


def read(name: str) -> str:
    if len(sys.argv) > 1:
        return (Path(sys.argv[1]) / name).read_text(encoding="utf-8")
    connection = HTTPSConnection(SOURCE_HOST, timeout=30)
    try:
        connection.request("GET", SOURCE_PATH + name)
        response = connection.getresponse()
        if response.status != 200:
            sys.exit(f"{name}: el servidor responde {response.status}")
        return response.read().decode("utf-8")
    finally:
        connection.close()


def links(cell: str) -> list[tuple[str, str]]:
    return [(label.split("#")[0].strip().lower(), url) for label, url in LINK.findall(cell)]


def parse_row(line: str) -> dict | None:
    cells = [cell.strip() for cell in line.strip().strip("|").split(" | ")]
    if len(cells) != 6 or cells[0] == "Canal" or cells[0] == "Emisora" or set(cells[0]) <= {"-", " "}:
        return None
    name, streams, web, logo, _epg, info = cells
    options = [{"format": f, "url": u} for f, u in links(streams) if f in PLAYABLE]
    if not options:
        return None
    channel = {"name": name, "options": options}
    if web_links := links(web):
        channel["web"] = web_links[0][1]
    if logo_links := links(logo):
        channel["logo"] = logo_links[0][1]
    if info != "-":
        channel["extra_info"] = info.split(",")
    return channel


def build(markdown: str, is_tv: bool) -> dict:
    countries: dict[str, dict[str, list]] = {"Spain": {}, "International": {}}
    section = ambit = ""
    for line in markdown.splitlines():
        if line.startswith("### "):
            ambit = line[4:].strip()
        elif line.startswith("## "):
            section = ambit = line[3:].strip()
        elif line.startswith("|") and (channel := parse_row(line)):
            foreign = section.startswith("Int. ") or section in INTERNATIONAL or (is_tv and section == "Musicales")
            name = "Generalistas" if is_tv and ambit == "Nacionales" else AMBITS.get(ambit, ambit)
            countries["International" if foreign else "Spain"].setdefault(name, []).append(channel)
    return {
        "license": {"source": "https://github.com/LaQuay/TDTChannels", "url": "https://www.apache.org/licenses/LICENSE-2.0"},
        "countries": [
            {"name": country, "ambits": [{"name": n, "channels": c} for n, c in ambits.items()]}
            for country, ambits in countries.items()
        ],
    }


def dump(data: dict) -> str:
    """JSON compacto con un canal por línea, para que los cambios se lean bien en Git."""
    text = json.dumps(data, ensure_ascii=False, separators=(",", ":"))
    return text.replace('{"name":', '\n{"name":') + "\n"


def main() -> None:
    OUT.mkdir(exist_ok=True)
    for source, target in (("TELEVISION.md", "tv.json"), ("RADIO.md", "radio.json")):
        data = build(read(source), is_tv=target == "tv.json")
        total = sum(len(a["channels"]) for c in data["countries"] for a in c["ambits"])
        if total < MIN_CHANNELS:
            sys.exit(f"{source}: solo {total} canales; revisa el formato de la fuente")
        (OUT / target).write_text(dump(data), encoding="utf-8")
        print(f"{target}: {total} canales")


if __name__ == "__main__":
    main()
