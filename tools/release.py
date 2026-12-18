"""Prepare Voice builds and check the complete set of release assets."""
import argparse
import json
from pathlib import Path
import re
from zipfile import ZipFile

from publish_curseforge import targets, verify_jar, store_changelog
from verify import INSTANCES, ROOT, one


def prepare(tag):
    gradle = (ROOT / 'build.gradle').read_text(encoding='utf-8')
    version = re.search(r"(?m)^version = '([0-9]+[.][0-9]+[.][0-9]+)'$", gradle)[1]
    base = 'v' + version
    if tag and not re.fullmatch(re.escape(base) + r'(?:-[A-Za-z0-9]+(?:[.-][A-Za-z0-9]+)*)?', tag):
        raise ValueError(f'Expected {base} or {base}-<preview>, got {tag}')
    if targets() != set(INSTANCES):
        raise ValueError('Gradle and verification matrices differ')
    notes = (ROOT / 'RELEASE_NOTES.md').read_text(encoding='utf-8')
    section = one(s for s in re.split(r'(?m)^## ', notes) if s.startswith(base + '\n'))
    zh, en = section.split('\n', 1)[1].split('\n----\n')
    if not zh.strip() or not en.strip():
        raise ValueError('Missing Chinese or English notes')
    store_changelog(section)
    return base, '## ' + (tag or base) + '\n' + section.split('\n', 1)[1]


def check(paths, base):
    seen = []
    for path in paths:
        _, loader, mc, _ = path.name.rsplit('-', 3)
        target = mc + '-' + loader.lower()
        verify_jar(path, base, target)
        with ZipFile(path) as jar:
            if jar.testzip() is not None:
                raise ValueError(f'Corrupt archive: {path}')
        seen.append(target)
    if sorted(seen) != sorted(INSTANCES):
        raise ValueError(f'Incomplete or duplicate installers: {seen}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--tag', default='')
    parser.add_argument('--dist', type=Path)
    args = parser.parse_args()
    base, body = prepare(args.tag)
    if args.dist:
        check(list(args.dist.glob('*.jar')), base)
        Path('release-notes.md').write_text(body, encoding='utf-8')
    else:
        print('targets=' + json.dumps(sorted(INSTANCES)))
