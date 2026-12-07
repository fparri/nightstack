#!/usr/bin/env python3
"""Fail CI on stale version markers; no external dependencies."""
from pathlib import Path
import re
root = Path(__file__).resolve().parents[1]
read = lambda file: (root / file).read_text(encoding='utf-8')
gradle = read('app/build.gradle')
version = re.search(r"versionName\s+['\"]([^'\"]+)['\"]", gradle).group(1)
code = re.search(r'versionCode\s+(\d+)', gradle).group(1)
master = read('MASTER_PROMPT.md')
assert re.search(r'^Baseline: '+re.escape(version)+r'\s*$',master,re.M), 'MASTER_PROMPT baseline stale'
assert re.search(r'^VersionCode: '+code+r'\s*$',master,re.M), 'MASTER_PROMPT versionCode stale'
for path in ('README.md','CHANGELOG.md','TEST_RESULTS.txt','docs/RELEASE_GATE.md','docs/UI_CHECKLIST.md'):
    assert version in '\n'.join(read(path).splitlines()[:6]), f'{path}: stale heading'
for path in ('app/src/main/java/it/nightstack/camera/MainActivity.java','app/src/main/java/it/nightstack/camera/ExifMetadata.java','app/src/main/java/it/nightstack/camera/CameraSelfTest.java','.github/workflows/build.yml'):
    assert version in read(path), f'{path}: missing release marker'
print(f'PASS release coherence: {version} / {code}')
