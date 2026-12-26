"""Verify a reviewed upstream release for both ARM targets and prepare its update channel."""
import argparse
import hashlib
import json
from pathlib import Path
import re
from urllib.request import urlopen

CHANNEL = Path(__file__).resolve().parents[1] / 'updates/moai-tube-v2.json'


def require(ok, name):
    if not ok:
        raise ValueError(f'Archivo o versión incompatible — {name}')


def main():
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument('version')
    args.add_argument('--local', type=Path, help='Carpeta de una Release ya descargada')
    args.add_argument('--write', action='store_true', help='Preparar el JSON en el clon local')
    opts = args.parse_args()
    v = opts.version
    require(re.fullmatch(r'[0-9]{1,3}(\.[0-9]{1,3}){2}', v), v)
    current = json.loads(CHANNEL.read_text())
    require(tuple(map(int, v.split('.'))) >= tuple(map(int, current['version'].split('.'))), v)

    def fetch(name, limit):
        url = f'https://github.com/dariomadeira/moai_tube/releases/download/v{v}/{name}'
        with ((opts.local / name).open('rb') if opts.local else urlopen(url, timeout=45)) as src:
            data = src.read(limit + 1)
        require(0 < len(data) <= limit, name)
        return data

    raw = fetch('manifest.json', 16384)
    manifest = json.loads(raw)
    require(manifest['version'] == v and manifest['id'] == 'moai_tube'
            and manifest['contractVersion'] == 1
            and manifest['entryClass'] == 'com.infomak.moai.tube.MoaiTubePlugin', 'manifest.json')
    pointer = dict(version=v, sha256=hashlib.sha256(raw).hexdigest())
    require(v != current['version'] or pointer == current, v)

    def verify(name, spec, limit, magic):
        data = fetch(name, limit)
        require(spec['path'] == name and data.startswith(magic)
                and hashlib.sha256(data).hexdigest() == spec['sha256'], name)
        print(name, len(data))

    verify('plugin.dex', manifest['dex'], 12000000, b'dex\n')
    verify('assets.zip', manifest['assets'], 4000000, b'PK')
    for abi, bits in [('armeabi-v7a', 1), ('arm64-v8a', 2)]:
        verify(f'libj2v8-{abi}.so', manifest['nativeLibs'][abi], 50000000, b'\x7fELF' + bytes([bits]))
    text = json.dumps(pointer, indent=2) + '\n'
    print(text)
    if opts.write:
        CHANNEL.write_text(text, encoding='utf-8')


if __name__ == '__main__':
    main()
