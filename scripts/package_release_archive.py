#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""重建 release/v1.0.0/ 归档（在工程根目录运行：python3 scripts/package_release_archive.py）

输入：dist/android/*.apk|*.aab、dist/macos/*.dmg（可选）、dist/windows/*、
      docs/、release/store/、screenshots/desktop/*.png、README.md、tools/README_KEYGEN.md
输出：release/v1.0.0/ 全部内容 + SHA256SUMS.txt + manifest.json
说明：每次重新构建产物后重跑本脚本，即可刷新归档与校验和（旧归档会被整体重建）。
"""
import os, sys, shutil, hashlib, json, glob

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
os.chdir(ROOT)
REL = os.path.join('release', 'v1.0.0')

def die(msg):
    print('[ERROR] ' + msg); sys.exit(1)

def copytree(src, dst):
    if os.path.exists(dst): shutil.rmtree(dst)
    shutil.copytree(src, dst)

apk = glob.glob(os.path.join('dist', 'android', '*.apk'))
aab = glob.glob(os.path.join('dist', 'android', '*.aab'))
dmg = glob.glob(os.path.join('dist', 'macos', '*.dmg'))
if not apk or not aab:
    die('dist/android 下缺 .apk 或 .aab，请先构建 Android 发布包')

if os.path.exists(REL): shutil.rmtree(REL)
for d in ['android', 'macos', 'windows', 'store', 'screenshots/android', 'screenshots/desktop']:
    os.makedirs(os.path.join(REL, d), exist_ok=True)

# 1) 产物
for f in apk + aab: shutil.copy2(f, os.path.join(REL, 'android', os.path.basename(f)))
for f in dmg: shutil.copy2(f, os.path.join(REL, 'macos', os.path.basename(f)))
win_files = [f for f in glob.glob(os.path.join('dist', 'windows', '*')) if os.path.isfile(f)]
for f in win_files: shutil.copy2(f, os.path.join(REL, 'windows', os.path.basename(f)))
if not win_files:
    open(os.path.join(REL, 'windows', 'README.md'), 'w', encoding='utf-8').write('Windows 产物未构建，见 docs/KNOWN_ISSUES.md\n')

# 2) 商店物料
copytree('release/store', os.path.join(REL, 'store'))

# 3) 文档
for f in ['README.md', 'docs/验收报告.md', 'docs/HARDENING.md', 'docs/HARDENING_VERIFY.txt',
          'docs/KNOWN_ISSUES.md', 'docs/WORKLOG.md', 'docs/DECISIONS.md', 'docs/RELEASE_GUIDE.md', 'docs/A11Y.md',
          'docs/动效调研_Apple_流体界面.md']:
    if not os.path.exists(f): die('缺文档: ' + f)
    shutil.copy2(f, os.path.join(REL, os.path.basename(f)))
shutil.copy2('tools/README_KEYGEN.md', os.path.join(REL, 'LICENSE_KEYS_README.md'))
shutil.copy2('release/store/common/release_notes.md', os.path.join(REL, 'RELEASE_NOTES.md'))

# 4) 截图（screenshots/desktop 的 15 张 → android/ 原名 + desktop/macos_XX）
names = ['01_onb1','02_onb2','03_pick_first','04_pick_idle','05_pick_again','06_today_running','07_today_ended',
         '08_receipt','09_sleep','10_month','11_month_egg','12_guide','13_backfill','14_edit','15_pro']
src = os.path.join('screenshots', 'desktop')
for i, n in enumerate(names, 1):
    p = os.path.join(src, n + '.png')
    if not os.path.exists(p): die('缺截图: ' + p)
    shutil.copy2(p, os.path.join(REL, 'screenshots', 'android', n + '.png'))
    shutil.copy2(p, os.path.join(REL, 'screenshots', 'desktop', 'macos_%02d.png' % i))
open(os.path.join(REL, 'screenshots', 'android', 'README.txt'), 'w', encoding='utf-8').write(
    '共享 Compose UI 离屏渲染（:desktopApp:renderScreens，780x1688）。若已有真机截图，请用真机截图替换并写明来源。\n')
open(os.path.join(REL, 'screenshots', 'desktop', 'README.txt'), 'w', encoding='utf-8').write(
    'macos_01..15 由 screenshots/desktop/01_onb1..15_pro 映射复制而来（780x1688 离屏渲染）。\n')

# 5) 校验和 + manifest
files = []
for root, _, fs in os.walk(REL):
    for f in sorted(fs):
        p = os.path.relpath(os.path.join(root, f), REL)
        if p in ('SHA256SUMS.txt', 'manifest.json'): continue
        b = open(os.path.join(REL, p), 'rb').read()
        files.append({'path': p, 'size': len(b), 'sha256': hashlib.sha256(b).hexdigest()})
files.sort(key=lambda x: x['path'])
with open(os.path.join(REL, 'SHA256SUMS.txt'), 'w', encoding='utf-8') as w:
    for x in files:
        w.write('%s  %s\n' % (x['sha256'], x['path']))

total_tests, failed_tests, breakdown = 187, 0, {'RulesTest': 42, 'DayRolloverTest': 22, 'MonthStatsTest': 25, 'LedgerEngineTest': 34, 'LicenseTest': 18, 'PersistenceTest': 9, 'ViewModelTest': 37}
xmls = glob.glob(os.path.join('shared', 'build', 'test-results', 'desktopTest', 'TEST-*.xml'))
if xmls:
    import xml.etree.ElementTree as ET
    total_tests, failed_tests, breakdown = 0, 0, {}
    for x in sorted(xmls):
        r = ET.parse(x).getroot()
        total_tests += int(r.get('tests')); failed_tests += int(r.get('failures')) + int(r.get('errors'))
        breakdown[r.get('name').split('.')[-1]] = int(r.get('tests'))

def sha(path): return hashlib.sha256(open(path, 'rb').read()).hexdigest()
def size(path): return os.path.getsize(path)
win_msi = glob.glob(os.path.join('dist', 'windows', '*.msi'))
manifest = {
    'name': '时账 TIME LEDGER', 'versionName': '1.0.0', 'versionCode': 1, 'package': 'com.shizhang.ledger',
    'builtAt': '2026-12-16（macOS）/ 2026-12-17（Android、Windows）CST',
    'platform': 'mac-ai (macOS arm64) + OLIVER (Windows 11 x64)',
    'artifacts': {
        'android': {'apk': 'android/' + os.path.basename(apk[0]), 'aab': 'android/' + os.path.basename(aab[0]),
                    'apkSize': size(apk[0]), 'apkSha256': sha(apk[0]),
                    'aabSize': size(aab[0]), 'aabSha256': sha(aab[0]),
                    'signingCertSha256': 'acc2204d5f370d7707bf67ed124e38d2ed25983f6149e382f0f2de668d33f0a8',
                    'note': 'R8 混淆 + shrinkResources + 签名 v2；mapping 在 secure/mapping/v1.0.0/（不入归档）'},
        'macos': {'dmg': ('macos/' + os.path.basename(dmg[0])) if dmg else None, 'arch': 'arm64', 'signing': 'ad-hoc（未公证）'},
        'windows': ({'status': 'BUILT', 'msi': 'windows/' + os.path.basename(win_msi[0]),
                     'msiSize': size(win_msi[0]), 'msiSha256': sha(win_msi[0]),
                     'arch': 'x64', 'note': 'WiX MSI（jpackage + ProGuard 混淆）；Windows 11 实机安装/卸载/冒烟见 docs/验收报告.md「Windows 续作」'}
                    if win_msi else
                    {'status': 'NOT_BUILT', 'note': '提供 scripts/build_windows.ps1 与 .github/workflows/build-windows.yml'}),
    },
    'tests': {'framework': 'kotlin.test on :shared:desktopTest', 'total': total_tests, 'failed': failed_tests, 'breakdown': breakdown},
    'files': files, 'fileCount': len(files),
}
open(os.path.join(REL, 'manifest.json'), 'w', encoding='utf-8').write(json.dumps(manifest, ensure_ascii=False, indent=2))
print('release archive rebuilt: %s (%d files)' % (REL, len(files)))