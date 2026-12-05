"""Verify the package's generated SHA-256 inventory against actual files."""
import hashlib
import re
import sys
from pathlib import Path, PurePosixPath

root = Path(sys.argv[1]).resolve(strict=True)
manifest = root / 'SHA256SUMS.txt'
expected = {}
for line in manifest.read_text(encoding='utf-8').splitlines():
    match = re.fullmatch(r'([0-9a-f]{64})  (.+)', line)
    if not match:
        raise ValueError(f'Invalid manifest line: {line!r}')
    digest, name = match.groups()
    path = PurePosixPath(name)
    if path.is_absolute() or '..' in path.parts or '\\' in name or name == 'SHA256SUMS.txt' or name in expected:
        raise ValueError(f'Unsafe or duplicate manifest path: {name!r}')
    expected[name] = digest
actual = {p.relative_to(root).as_posix() for p in root.rglob('*') if p.is_file() and p != manifest}
if actual != set(expected):
    raise ValueError(f'Package inventory mismatch: missing={sorted(set(expected) - actual)}, extra={sorted(actual - set(expected))}')
for name, digest in expected.items():
    with (root / name).open('rb') as stream:
        h = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            h.update(chunk)
    if h.hexdigest() != digest:
        raise ValueError(f'SHA-256 mismatch: {name}')
print(f'Package SHA-256 inventory verified: {len(expected)} files')
