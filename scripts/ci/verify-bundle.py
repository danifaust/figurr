"""Validate the release bundle with a checksum-pinned official Google tool."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import struct
import subprocess
import tempfile
import urllib.request
import xml.etree.ElementTree as ET
import zipfile

TOOL_VERSION = '1.18.0'
TOOL_SHA256 = '78343764d2e79c8f55710378b04981fcb1e46daebfc3b5dc577778082e6a98fd'
TOOL_URL = f'https://github.com/google/bundletool/releases/download/{TOOL_VERSION}/bundletool-all-{TOOL_VERSION}.jar'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('bundle', type=Path)
    parser.add_argument('--tool', type=Path)
    args = parser.parse_args()
    tool = args.tool or Path(os.environ.get('RUNNER_TEMP', tempfile.gettempdir())) / f'bundletool-{TOOL_VERSION}.jar'
    if not tool.exists():
        tool.parent.mkdir(parents=True, exist_ok=True)
        partial = tool.with_suffix('.partial')
        with urllib.request.urlopen(TOOL_URL, timeout=120) as response, partial.open('wb') as out:
            while chunk := response.read(1024 * 1024):
                out.write(chunk)
        if hashlib.sha256(partial.read_bytes()).hexdigest() != TOOL_SHA256:
            raise SystemExit('Bundletool SHA-256 mismatch; refusing to execute it.')
        partial.replace(tool)
    if hashlib.sha256(tool.read_bytes()).hexdigest() != TOOL_SHA256:
        raise SystemExit('Bundletool SHA-256 mismatch; refusing to execute it.')
    java = ['java', '-jar', str(tool)]
    subprocess.run(java + ['validate', f'--bundle={args.bundle}'], check=True, stdout=subprocess.DEVNULL)
    manifest = ET.fromstring(subprocess.check_output(java + ['dump', 'manifest', f'--bundle={args.bundle}', '--module=base']))
    android = '{http://schemas.android.com/apk/res/android}'
    if manifest.get('package') != 'com.danifaust.figurr':
        raise SystemExit('Unexpected application ID.')
    if int(manifest.find('uses-sdk').get(android + 'targetSdkVersion')) < 36:
        raise SystemExit('The bundle must target API 36 or higher.')
    if manifest.find('application').get(android + 'debuggable', 'false') != 'false':
        raise SystemExit('Refusing a debuggable release bundle.')
    config = json.loads(subprocess.check_output(java + ['dump', 'config', f'--bundle={args.bundle}']))
    optimizations = config['optimizations']
    dimensions = optimizations['splitsConfig']['splitDimension']
    if not any(d.get('value') == 'LANGUAGE' and d.get('negate') for d in dimensions):
        raise SystemExit('All app languages must remain available offline.')
    if optimizations['uncompressNativeLibraries'].get('alignment') != 'PAGE_ALIGNMENT_16K':
        raise SystemExit('The bundle must request 16 KB native alignment.')
    with zipfile.ZipFile(args.bundle) as archive:
        libraries = [n for n in archive.namelist() if n.startswith('base/lib/') and n.endswith('.so')]
        if {n.split('/')[2] for n in libraries} != {'arm64-v8a', 'x86_64'}:
            raise SystemExit('Missing a supported native ABI.')
        for name in libraries:
            data = archive.read(name)
            if data[:6] != b'\x7fELF\x02\x01':
                raise SystemExit('Expected a little-endian 64-bit native library.')
            offset = struct.unpack_from('<Q', data, 32)[0]
            entry_size, count = struct.unpack_from('<HH', data, 54)
            for index in range(count):
                header = struct.unpack_from('<IIQQQQQQ', data, offset + index * entry_size)
                if header[0] == 1 and header[-1] < 16384:
                    raise SystemExit(f'Native ELF alignment below 16 KB: {name}')
    print(json.dumps({'package': manifest.get('package'), 'version': manifest.get(android + 'versionName'),
                      'code': manifest.get(android + 'versionCode'), 'targetApi': manifest.find('uses-sdk').get(android + 'targetSdkVersion'),
                      'bundletool': 'passed', 'offlineLanguages': True, 'native16KB': True}))


if __name__ == '__main__':
    main()
