"""Builds app/src/main/assets/basemap.bin: state lines and coasts as lon/lat polylines.

Usage: python tools/build_basemap.py states-10m.json countries-10m.json
Get the inputs with `npm pack us-atlas@3.0.1` and `npm pack world-atlas@2.0.2`
(US Census Bureau and Natural Earth data, both public domain).

Format, big endian: int line count, then per line an int point count and that many
pairs of ints (lon, lat) in 1/10000 degree.
"""
import json
import os
import struct
import sys

WEST, EAST, SOUTH, NORTH = -131.0, -58.0, 22.0, 60.0
TOLERANCE = 0.002  # degrees


def decode(topo):
    sx, sy = topo["transform"]["scale"]
    tx, ty = topo["transform"]["translate"]
    arcs = []
    for arc in topo["arcs"]:
        x = y = 0
        points = []
        for dx, dy in arc:
            x += dx
            y += dy
            points.append((x * sx + tx, y * sy + ty))
        arcs.append(points)
    return arcs


def used_arcs(node, found):
    if isinstance(node, int):
        found.add(node if node >= 0 else ~node)
    else:
        for child in node:
            used_arcs(child, found)
    return found


def simplify(points):
    keep = {0, len(points) - 1}
    stack = [(0, len(points) - 1)]
    while stack:
        a, b = stack.pop()
        (ax, ay), (bx, by) = points[a], points[b]
        length = ((bx - ax) ** 2 + (by - ay) ** 2) ** 0.5
        worst, index = 0.0, None
        for i in range(a + 1, b):
            px, py = points[i]
            if length == 0:
                d = ((px - ax) ** 2 + (py - ay) ** 2) ** 0.5
            else:
                d = abs((bx - ax) * (ay - py) - (ax - px) * (by - ay)) / length
            if d > worst:
                worst, index = d, i
        if worst > TOLERANCE:
            keep.add(index)
            stack += [(a, index), (index, b)]
    return [points[i] for i in sorted(keep)]


def inside(points):
    return any(WEST < x < EAST and SOUTH < y < NORTH for x, y in points)


def split(points, size=200):
    """Short lines let the app skip the ones that are off screen."""
    for i in range(0, len(points) - 1, size):
        yield points[i:i + size + 1]


def main(states_path, countries_path):
    states = json.load(open(states_path, encoding="utf-8"))
    lines = decode(states)
    countries = json.load(open(countries_path, encoding="utf-8"))
    by_name = {
        g["properties"]["name"]: used_arcs(g["arcs"], set())
        for g in countries["objects"]["countries"]["geometries"]
    }
    # The US outline is already in the states file
    arcs = decode(countries)
    others = (by_name["Canada"] | by_name["Mexico"]) - by_name["United States of America"]
    lines += [arcs[i] for i in sorted(others)]

    out = [piece for line in lines if inside(line) for piece in split(simplify(line)) if inside(piece)]
    target = os.path.join(os.path.dirname(__file__), "../SnowMapApp/app/src/main/assets/basemap.bin")
    with open(target, "wb") as f:
        f.write(struct.pack(">i", len(out)))
        for line in out:
            f.write(struct.pack(">i", len(line)))
            for x, y in line:
                f.write(struct.pack(">ii", round(x * 10000), round(y * 10000)))
    print(len(out), "lines,", sum(map(len, out)), "points")


if __name__ == "__main__":
    main(*sys.argv[1:])
