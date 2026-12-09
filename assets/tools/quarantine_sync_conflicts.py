#!/usr/bin/env python3
"""Move untracked Java sync-conflict copies outside the project (dry run by default)."""
import argparse
from datetime import datetime
from pathlib import Path
import shutil
import subprocess
import os


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--apply', action='store_true', help='Move the listed files, rather than only listing them')
    args = parser.parse_args()
    root = Path(__file__).resolve().parent.parent
    src = root / 'innerProy' / 'src'
    if not src.is_dir():
        raise SystemExit('Run the script from a complete DeustoMurder checkout.')
    tracked_raw = subprocess.check_output(['git', 'ls-files', '-z'], cwd=root)
    tracked = {os.fsdecode(name) for name in tracked_raw.split(b'\0') if name}
    matches = []
    for path in sorted(src.rglob('*.java')):
        if ' - ' not in path.name or ' conflict ' not in path.name or path.is_symlink():
            continue
        original = path.with_name(path.name.split(' - ', 1)[0] + '.java')
        rel = path.relative_to(root).as_posix()
        original_rel = original.relative_to(root).as_posix()
        if rel in tracked or original_rel not in tracked or not original.is_file():
            print('SKIP (tracked conflict or no tracked original):', rel)
            continue
        matches.append(path)
        print('MOVE' if args.apply else 'WOULD MOVE', rel)
    print(f'{len(matches)} untracked duplicate(s) eligible for quarantine.')
    if not args.apply or not matches:
        return
    destination = root.parent / (root.name + '_sync_conflicts_' + datetime.now().strftime('%Y%m%d_%H%M%S_%f'))
    destination.mkdir(exist_ok=False)
    for path in matches:
        target = destination / path.relative_to(root)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.move(str(path), str(target))
    print('Quarantine (nothing deleted):', destination)


if __name__ == '__main__':
    main()
