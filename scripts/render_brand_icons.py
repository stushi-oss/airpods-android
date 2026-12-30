#!/usr/bin/env python3
"""Render review PNGs directly from the production Android vector resources.

The helper masks the central 72 units of the 108-unit adaptive-icon layer, which
is the launcher-visible viewport. It never redraws the brand geometry by hand.
"""

from __future__ import annotations

import html
import json
import math
import os
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
OUT = ROOT / "docs" / "design" / "brand-v2"
ANDROID = "{http://schemas.android.com/apk/res/android}"
HELPER = Path(__file__).with_name("render_svg_batch.cjs")

MASK_DEFS = {
    "circle": '<circle cx="54" cy="54" r="36" />',
    "rounded-square": '<rect x="18" y="18" width="72" height="72" rx="16.5" ry="16.5" />',
}


def squircle_path(exponent: float = 4.5, steps: int = 360) -> str:
    points = []
    for index in range(steps):
        angle = 2 * math.pi * index / steps
        cosine, sine = math.cos(angle), math.sin(angle)
        x = 54 + 36 * math.copysign(abs(cosine) ** (2 / exponent), cosine)
        y = 54 + 36 * math.copysign(abs(sine) ** (2 / exponent), sine)
        points.append(f"{x:.3f},{y:.3f}")
    return "M" + " L".join(points) + " Z"


MASK_DEFS["squircle"] = f'<path d="{squircle_path()}" />'


def color_resources() -> dict[str, str]:
    root = ET.parse(RES / "values" / "colors.xml").getroot()
    return {entry.attrib["name"]: entry.text.strip() for entry in root.findall("color")}


def resolved_color(raw: str | None, colors: dict[str, str]) -> str | None:
    if raw is None or raw == "@android:color/transparent":
        return None
    if raw.startswith("@color/"):
        raw = colors[raw.removeprefix("@color/")]
    if raw.startswith("#") and len(raw) == 9:
        alpha = int(raw[1:3], 16)
        if alpha == 0:
            return None
        if alpha != 255:
            raise ValueError(f"Expected an opaque vector color, got {raw}")
        return "#" + raw[3:]
    return raw


def vector_paths(path: Path, colors: dict[str, str], tint: str | None = None) -> str:
    root = ET.parse(path).getroot()
    output = []
    for element in root.findall("path"):
        get = lambda name: element.attrib.get(ANDROID + name)
        fill = resolved_color(get("fillColor"), colors)
        stroke = resolved_color(get("strokeColor"), colors)
        if tint is not None:
            fill = tint if fill is not None else None
            stroke = tint if stroke is not None else None
        if fill is None and stroke is None:
            continue
        parts = [
            f'd="{html.escape(get("pathData"), quote=True)}"',
            f'fill="{fill or "none"}"',
        ]
        fill_type = get("fillType")
        if fill_type:
            parts.append(f'fill-rule="{html.escape(fill_type, quote=True)}"')
        if stroke is not None:
            parts.extend(
                [
                    f'stroke="{stroke}"',
                    f'stroke-width="{get("strokeWidth") or 1}"',
                    f'stroke-linecap="{get("strokeLineCap") or "butt"}"',
                    f'stroke-linejoin="{get("strokeLineJoin") or "miter"}"',
                ]
            )
        output.append("<path " + " ".join(parts) + " />")
    return "".join(output)


def load_layers() -> tuple[str, str, str]:
    colors = color_resources()
    background = vector_paths(RES / "drawable" / "ic_launcher_background.xml", colors)
    foreground = vector_paths(RES / "drawable" / "ic_launcher_foreground.xml", colors)
    # The tint is a preview-only Material You simulation; geometry still comes
    # from ic_launcher_monochrome.xml.
    monochrome = vector_paths(
        RES / "drawable" / "ic_launcher_monochrome.xml", colors, tint="#7D4035"
    )
    return background, foreground, monochrome


def standalone_svg(mask: str, layer: str, drawable: str) -> str:
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{layer}" height="{layer}" '
        f'viewBox="18 18 72 72"><defs><clipPath id="mask">{MASK_DEFS[mask]}</clipPath>'
        f'</defs><g clip-path="url(#mask)">{drawable}</g></svg>'
    )


def card_svg(
    title: str,
    subtitle: str,
    footer: str,
    background: str,
    foreground: str,
    *,
    themed: bool,
) -> str:
    width, height = 1080, 1790
    parts = [
        f'<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" '
        f'width="{width}" height="{height}" viewBox="0 0 {width} {height}">',
        '<defs>',
    ]
    for kind, mask in MASK_DEFS.items():
        layer = (
            f'<rect x="0" y="0" width="108" height="108" fill="#F2DDD6" />{foreground}'
            if themed
            else background + foreground
        )
        parts.append(
            f'<clipPath id="clip-{kind}">{mask}</clipPath>'
            f'<symbol id="icon-{kind}" viewBox="18 18 72 72">'
            f'<g clip-path="url(#clip-{kind})">{layer}</g></symbol>'
        )
    parts.extend(
        [
            '</defs>',
            '<rect width="1080" height="1790" fill="#F4F0E7" />',
            '<text x="52" y="60" font-family="PingFang SC, Arial, sans-serif" '
            'font-size="34" font-weight="700" fill="#10282D">' + html.escape(title) + '</text>',
            '<text x="52" y="94" font-family="PingFang SC, Arial, sans-serif" '
            'font-size="17" fill="#52666A">' + html.escape(subtitle) + '</text>',
            '<text x="344" y="133" text-anchor="middle" font-family="Arial, sans-serif" '
            'font-size="16" font-weight="700" fill="#8F3F33">48 px</text>',
            '<text x="488" y="133" text-anchor="middle" font-family="Arial, sans-serif" '
            'font-size="16" font-weight="700" fill="#8F3F33">96 px</text>',
            '<text x="811" y="133" text-anchor="middle" font-family="Arial, sans-serif" '
            'font-size="16" font-weight="700" fill="#8F3F33">432 px</text>',
        ]
    )
    rows = [
        ("circle", "CIRCLE", 148),
        ("rounded-square", "ROUNDED SQUARE", 684),
        ("squircle", "SQUIRCLE", 1220),
    ]
    for kind, label, top in rows:
        parts.extend(
            [
                f'<rect x="34" y="{top - 14}" width="1012" height="508" rx="30" fill="#FFFDF8" '
                'stroke="#D7D7CD" stroke-width="1.5" />',
                f'<text x="68" y="{top + 255}" font-family="Arial, sans-serif" font-size="21" '
                f'font-weight="700" letter-spacing="1.5" fill="#10282D">{label}</text>',
                f'<use xlink:href="#icon-{kind}" x="320" y="{top + 224}" width="48" height="48" />',
                f'<use xlink:href="#icon-{kind}" x="400" y="{top + 200}" width="96" height="96" />',
                f'<use xlink:href="#icon-{kind}" x="595" y="{top + 32}" width="432" height="432" />',
            ]
        )
    parts.append(
        '<text x="52" y="1766" font-family="PingFang SC, Arial, sans-serif" '
        'font-size="16" fill="#52666A">' + html.escape(footer) + '</text></svg>'
    )
    return "".join(parts)


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    background, foreground, monochrome = load_layers()
    jobs: list[dict[str, str | int]] = []
    with tempfile.TemporaryDirectory(prefix="lilt-icon-preview-") as temp_name:
        temp = Path(temp_name)

        def queue(name: str, svg: str, size: int, height: int | None = None) -> None:
            svg_path = temp / f"{name}.svg"
            svg_path.write_text(svg, encoding="utf-8")
            job = {"svg": str(svg_path), "png": str(OUT / f"{name}.png"), "size": size}
            if height is not None:
                job["height"] = height
            jobs.append(job)

        for mask in MASK_DEFS:
            for size in (48, 96, 432):
                queue(
                    f"lilt-icon-{mask}-{size}",
                    standalone_svg(mask, str(size), background + foreground),
                    size,
                )
                queue(
                    f"lilt-themed-{mask}-{size}",
                    standalone_svg(
                        mask,
                        str(size),
                        '<rect x="0" y="0" width="108" height="108" fill="#F2DDD6" />'
                        + monochrome,
                    ),
                    size,
                )

        queue(
            "lilt-icon-preview",
            card_svg(
                "栖声 / Lilt · adaptive icon",
                "Final vector resources shown at native export sizes under three launcher masks.",
                "Source: ic_launcher_background.xml + ic_launcher_foreground.xml · 72-unit visible viewport.",
                background,
                foreground,
                themed=False,
            ),
            1080,
            1790,
        )
        queue(
            "lilt-themed-icon-preview",
            card_svg(
                "栖声 / Lilt · Android 13+ themed icon",
                "Monochrome mask rendered with a simulated Material You clay palette.",
                "Source: ic_launcher_monochrome.xml · Launchers choose the final Material You colors.",
                background,
                monochrome,
                themed=True,
            ),
            1080,
            1790,
        )
        manifest = temp / "jobs.json"
        manifest.write_text(json.dumps(jobs), encoding="utf-8")
        env = os.environ.copy()
        subprocess.run(["node", str(HELPER), str(manifest)], env=env, check=True)
    for job in jobs:
        print(Path(str(job["png"])).relative_to(ROOT))


if __name__ == "__main__":
    main()
