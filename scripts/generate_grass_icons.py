#!/usr/bin/env python3
"""Generate the grass-block launcher assets without external image libraries."""
from pathlib import Path
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1]


def rgba(value):
    value = value.lstrip('#')
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


class Canvas:
    def __init__(self, size):
        self.size = size
        self.content_scale = 1.0
        self.pixels = bytearray(size * size * 4)

    def pixel(self, x, y, color):
        if not (0 <= x < self.size and 0 <= y < self.size):
            return
        index = (y * self.size + x) * 4
        alpha = color[3]
        if alpha == 255:
            self.pixels[index:index + 4] = bytes(color)
            return
        if alpha == 0:
            return
        old = self.pixels[index:index + 4]
        old_alpha = old[3]
        inverse = 255 - alpha
        out_alpha = alpha + (old_alpha * inverse + 127) // 255
        denominator = out_alpha * 255
        for channel in range(3):
            numerator = color[channel] * alpha * 255 + old[channel] * old_alpha * inverse
            self.pixels[index + channel] = (numerator + denominator // 2) // denominator
        self.pixels[index + 3] = out_alpha

    def polygon(self, points, color):
        scale = self.size / 512
        points = [((256 + (x - 256) * self.content_scale) * scale,
                   (256 + (y - 256) * self.content_scale) * scale) for x, y in points]
        min_y = max(0, int(min(y for _, y in points)))
        max_y = min(self.size - 1, int(max(y for _, y in points)) + 1)
        for y in range(min_y, max_y + 1):
            scan_y = y + 0.5
            intersections = []
            for index, (x1, y1) in enumerate(points):
                x2, y2 = points[(index + 1) % len(points)]
                if (y1 <= scan_y < y2) or (y2 <= scan_y < y1):
                    intersections.append(x1 + (scan_y - y1) * (x2 - x1) / (y2 - y1))
            intersections.sort()
            for index in range(0, len(intersections) - 1, 2):
                start = max(0, int(intersections[index] + 0.5))
                end = min(self.size - 1, int(intersections[index + 1] - 0.5))
                for x in range(start, end + 1):
                    self.pixel(x, y, color)

    def circle(self, inset, color):
        scale = self.size / 512
        center = self.size / 2
        radius = (self.size - 2 * inset * scale) / 2
        radius_squared = radius * radius
        for y in range(self.size):
            for x in range(self.size):
                dx = x + 0.5 - center
                dy = y + 0.5 - center
                if dx * dx + dy * dy <= radius_squared:
                    self.pixel(x, y, color)

    def rounded_rect(self, inset, radius, color):
        scale = self.size / 512
        left = inset * scale
        top = inset * scale
        right = (512 - inset) * scale
        bottom = (512 - inset) * scale
        radius *= scale
        for y in range(self.size):
            for x in range(self.size):
                nearest_x = min(max(x + 0.5, left + radius), right - radius)
                nearest_y = min(max(y + 0.5, top + radius), bottom - radius)
                if left <= x + 0.5 <= right and top <= y + 0.5 <= bottom:
                    if ((x + 0.5 - nearest_x) ** 2 + (y + 0.5 - nearest_y) ** 2
                            <= radius * radius or
                            (left + radius <= x + 0.5 <= right - radius) or
                            (top + radius <= y + 0.5 <= bottom - radius)):
                        self.pixel(x, y, color)

    def save(self, path):
        path = Path(path)
        path.parent.mkdir(parents=True, exist_ok=True)
        raw = bytearray()
        stride = self.size * 4
        for y in range(self.size):
            raw.append(0)
            raw.extend(self.pixels[y * stride:(y + 1) * stride])

        def chunk(kind, data):
            return (struct.pack('>I', len(data)) + kind + data
                    + struct.pack('>I', zlib.crc32(kind + data) & 0xffffffff))

        png = b'\x89PNG\r\n\x1a\n'
        png += chunk(b'IHDR', struct.pack('>IIBBBBB', self.size, self.size, 8, 6, 0, 0, 0))
        png += chunk(b'IDAT', zlib.compress(bytes(raw), 9))
        png += chunk(b'IEND', b'')
        path.write_bytes(png)


DIRT_LEFT = '#76503a'
DIRT_RIGHT = '#5d4034'
GRASS_LEFT = '#4e9e45'
GRASS_RIGHT = '#3f8639'
GRASS_TOP = '#78c957'


def draw_cube(canvas, notification=False):
    white = rgba('#ffffff')
    colors = {key: white if notification else rgba(value) for key, value in {
        'left': DIRT_LEFT, 'right': DIRT_RIGHT, 'grass_left': GRASS_LEFT,
        'grass_right': GRASS_RIGHT, 'top': GRASS_TOP, 'light': '#91dc68',
        'dark': '#68b94e', 'pixel': '#65b84e', 'dirt_light': '#8a6043',
        'dirt_dark': '#5f4032', 'dirt_mid': '#794e38',
    }.items()}
    if notification:
        canvas.polygon([(256, 54), (466, 162), (256, 270), (46, 162)], white)
        canvas.polygon([(46, 162), (256, 270), (256, 478), (46, 370)], (255, 255, 255, 215))
        canvas.polygon([(256, 270), (466, 162), (466, 370), (256, 478)], (255, 255, 255, 165))
        return
    canvas.polygon([(60, 174), (256, 276), (256, 466), (60, 364)], colors['left'])
    canvas.polygon([(256, 276), (452, 174), (452, 364), (256, 466)], colors['right'])
    for points, key in [
        ([(100, 282), (140, 302), (140, 342), (100, 322)], 'dirt_light'),
        ([(164, 330), (204, 350), (204, 390), (164, 370)], 'dirt_dark'),
        ([(224, 288), (244, 298), (244, 338), (224, 328)], 'dirt_light'),
        ([(282, 350), (322, 330), (322, 370), (282, 390)], 'dirt_mid'),
        ([(342, 302), (382, 282), (382, 322), (342, 342)], 'dirt_light'),
        ([(402, 260), (432, 244), (432, 284), (402, 300)], 'dirt_dark'),
    ]:
        canvas.polygon(points, colors[key])
    canvas.polygon([(60, 174), (256, 276), (256, 314), (60, 212)], colors['grass_left'])
    canvas.polygon([(256, 276), (452, 174), (452, 212), (256, 314)], colors['grass_right'])
    for points in [
        [(86, 190), (110, 202), (110, 246), (86, 234)],
        [(142, 222), (166, 234), (166, 270), (142, 258)],
        [(202, 254), (226, 266), (226, 306), (202, 294)],
        [(286, 266), (310, 254), (310, 294), (286, 306)],
        [(346, 234), (370, 222), (370, 258), (346, 270)],
        [(402, 202), (426, 190), (426, 234), (402, 246)],
    ]:
        canvas.polygon(points, colors['pixel'])
    canvas.polygon([(256, 74), (452, 174), (256, 276), (60, 174)], colors['top'])
    for points, key in [
        ([(112, 142), (160, 118), (208, 142), (160, 166)], 'light'),
        ([(304, 118), (352, 142), (304, 166), (256, 142)], 'dark'),
        ([(160, 190), (208, 166), (256, 190), (208, 214)], 'dark'),
        ([(352, 190), (400, 166), (448, 190), (400, 214)], 'light'),
    ]:
        canvas.polygon(points, colors[key])


def render(size, background=True, notification=False, content_scale=1.0, round_icon=False):
    canvas = Canvas(size)
    canvas.content_scale = content_scale
    if background and not notification:
        if round_icon:
            canvas.circle(8, rgba('#151a1e'))
            canvas.circle(9, rgba('#33443b'))
            canvas.circle(11, rgba('#151a1e'))
        else:
            canvas.rounded_rect(8, 112, rgba('#151a1e'))
            canvas.rounded_rect(9, 111, rgba('#33443b'))
            canvas.rounded_rect(11, 109, rgba('#151a1e'))
    draw_cube(canvas, notification)
    return canvas


def main():
    for density, size in [('mdpi', 48), ('hdpi', 72), ('xhdpi', 96), ('xxhdpi', 144), ('xxxhdpi', 192)]:
        folder = ROOT / 'app_mojo/src/main/res' / ('mipmap-' + density)
        render(size).save(folder / 'ic_launcher.png')
        render(size, content_scale=0.78, round_icon=True).save(folder / 'ic_launcher_round.png')
        foreground_size = size * 108 // 48
        render(foreground_size, background=False, content_scale=0.72).save(
            folder / 'ic_launcher_foreground.png')
    for density, size in [('mdpi', 24), ('hdpi', 36), ('xhdpi', 48), ('xxhdpi', 72), ('xxxhdpi', 96)]:
        render(size, background=False, notification=True).save(
            ROOT / 'app_mojo/src/main/res' / ('drawable-' + density) / 'notif_icon.png')
    render(512).save(ROOT / 'app_mojo/src/main/ic_launcher-playstore.png')
    render(512).save(ROOT / 'branding/orbit-icon.png')
    render(512).save(ROOT / 'app_mojo/src/nightlyIntro/assets/orbit_intro/orbit-icon.png')
    render(1024).save(ROOT / 'app_mojo/src/main/assets/mojo.png')
    (ROOT / 'docs').mkdir(exist_ok=True)
    (ROOT / 'docs/icon.svg').write_text((ROOT / 'branding/grass-block.svg').read_text())


if __name__ == '__main__':
    main()
