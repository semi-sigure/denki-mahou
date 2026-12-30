#!/usr/bin/env python3
"""画面なしのNeoForgeサーバーでmodpackを自動テストする。

使い方: python3 tests/server/run.py --mods <modsフォルダ> [--work <作業場所>] [--kubejs <別のkubejs>] --accept-eula
結果は <作業場所>/report.md に出る。NGがあれば終了コード1。
"""
import argparse, glob, hashlib, json, os, re, shutil, subprocess, sys, zipfile

NEO = '21.1.269'
MC = '1.21.1'
FORM = '1.21.1-20240808.144430'
HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
CLIENT_ONLY = ('sodium', 'entityculling')  # 画面用なのでサーバーでは外す


def curl(url):
    return subprocess.check_output(['curl', '-sSfL', '--retry', '3', url])


def install(srv):
    """サーバー本体を入れる。対応表だけは、つながりやすい公式の置き場所から先に取る"""
    if os.path.exists(f'{srv}/libraries/net/neoforged/neoforge/{NEO}/neoforge-{NEO}-server.jar'):
        return
    os.makedirs(srv, exist_ok=True)
    src, fixed = f'{srv}/installer.jar', f'{srv}/installer-fixed.jar'
    with open(src, 'wb') as f:
        f.write(curl(f'https://maven.neoforged.net/releases/net/neoforged/neoforge/{NEO}/neoforge-{NEO}-installer.jar'))
    versions = json.loads(curl('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'))['versions']
    meta = json.loads(curl(next(v['url'] for v in versions if v['id'] == MC)))['downloads']['server_mappings']
    data = curl(meta['url'])
    if hashlib.sha1(data).hexdigest() != meta['sha1']:
        sys.exit('対応表のダウンロードが壊れています')
    out = f'{srv}/libraries/net/minecraft/server/{FORM}'
    os.makedirs(out, exist_ok=True)
    with open(f'{out}/server-{FORM}-mappings.txt', 'wb') as f:
        f.write(data)
    with zipfile.ZipFile(src) as i, zipfile.ZipFile(fixed, 'w', zipfile.ZIP_DEFLATED) as o:
        for n in i.namelist():
            if re.fullmatch(r'META-INF/[^/]+\.(SF|RSA|DSA|EC)', n):
                continue
            b = i.read(n)
            if n == 'install_profile.json':
                p = json.loads(b)
                p['processors'] = [x for x in p['processors'] if 'DOWNLOAD_MOJMAPS' not in x['args']]
                b = json.dumps(p)
            o.writestr(n, b)
    subprocess.run(['java', '-jar', os.path.basename(fixed), '--installServer'], cwd=srv, check=True, stdout=subprocess.DEVNULL)


def build(srv):
    """テスト用modをコンパイルしてmodsに入れる"""
    cls = f'{srv}/test-classes'
    shutil.rmtree(cls, ignore_errors=True)
    net = f'{srv}/libraries/net'
    first = [f'{net}/neoforged/neoforge/{NEO}/neoforge-{NEO}-server.jar',
             f'{net}/neoforged/neoforge/{NEO}/neoforge-{NEO}-universal.jar',
             f'{net}/minecraft/server/{FORM}/server-{FORM}-srg.jar']
    rest = [j for j in glob.glob(f'{srv}/libraries/**/*.jar', recursive=True) if 'installertools' not in j and '/net/minecraft/' not in j]
    cp = ':'.join(first + rest + glob.glob(f'{srv}/mods/*.jar'))
    r = subprocess.run(['javac', '-proc:none', '-nowarn', '-encoding', 'UTF-8', '--release', '21', '-cp', cp, '-d', cls,
                        f'{HERE}/src/denkitest/DenkiTest.java'], capture_output=True, text=True)
    if r.returncode:
        sys.exit(r.stderr)
    with zipfile.ZipFile(f'{srv}/mods/denkitest.jar', 'w') as z:
        z.write(f'{HERE}/META-INF/neoforge.mods.toml', 'META-INF/neoforge.mods.toml')
        for f in glob.glob(f'{cls}/**/*.class', recursive=True):
            z.write(f, os.path.relpath(f, cls))


def main():
    a = argparse.ArgumentParser()
    a.add_argument('--mods', required=True)
    a.add_argument('--work', default=os.path.join(REPO, 'dist', 'test-server'))
    a.add_argument('--kubejs', default=os.path.join(REPO, 'kubejs'))
    a.add_argument('--accept-eula', action='store_true', help='MinecraftのEULA(https://aka.ms/MinecraftEULA)に同意済み')
    a = a.parse_args()
    if not a.accept_eula:
        sys.exit('EULAに同意したうえで --accept-eula を付けてください')
    srv = os.path.abspath(a.work)
    install(srv)

    # 毎回まっさらな状態から始める
    for d in ('world', 'logs', 'crash-reports', 'kubejs', 'mods', 'config', 'local'):
        shutil.rmtree(f'{srv}/{d}', ignore_errors=True)
    if os.path.exists(f'{srv}/denkitest.json'):
        os.remove(f'{srv}/denkitest.json')
    os.makedirs(f'{srv}/mods')
    for j in glob.glob(os.path.join(glob.escape(a.mods), '*.jar')):
        if not os.path.basename(j).startswith(CLIENT_ONLY):
            shutil.copy(j, f'{srv}/mods/')
    shutil.copytree(a.kubejs, f'{srv}/kubejs')
    shutil.copytree(os.path.join(REPO, 'config'), f'{srv}/config')
    build(srv)
    with open(f'{srv}/eula.txt', 'w') as f:
        f.write('eula=true\n')
    with open(f'{srv}/server.properties', 'w') as f:
        f.write('online-mode=false\nserver-ip=127.0.0.1\nlevel-seed=1\nview-distance=4\nsimulation-distance=4\n'
                'spawn-protection=0\nmax-tick-time=-1\nsync-chunk-writes=false\n')

    with open(f'{srv}/console.txt', 'w') as out:
        try:
            code = subprocess.run(['java', '-Xmx4G', f'@libraries/net/neoforged/neoforge/{NEO}/unix_args.txt', 'nogui'],
                                  cwd=srv, stdin=subprocess.DEVNULL, stdout=out, stderr=subprocess.STDOUT, timeout=900).returncode
        except subprocess.TimeoutExpired:
            code = '15分で時間切れ'

    path = f'{srv}/denkitest.json'
    data = json.load(open(path, encoding='utf-8')) if os.path.exists(path) else {'results': [], 'info': []}
    res = data['results']

    def add(name, ok, detail=''):
        res.append({'group': 'クラッシュとログ', 'name': name, 'ok': ok, 'detail': detail})
    add('テストが最後まで動いた', bool(data['info']), 'console.txt を確認')
    add('サーバーが正常に終了した', code == 0, f'終了コード {code}')
    crash = os.listdir(f'{srv}/crash-reports') if os.path.isdir(f'{srv}/crash-reports') else []
    con = open(f'{srv}/console.txt', encoding='utf-8', errors='replace').read()
    qe = [l for l in con.splitlines() if re.search(r'ftb.?quests', l, re.I) and re.search(r'/(ERROR|FATAL)\]', l)]
    add('FTB Questsの読み込みエラーがない', not qe, ' / '.join(qe[:3])[:600])
    add('クラッシュレポートがない', not crash, ', '.join(crash))
    for kind in ('startup', 'server'):
        p = f'{srv}/logs/kubejs/{kind}.log'
        text = open(p, encoding='utf-8', errors='replace').read() if os.path.exists(p) else ''
        bad = [l for l in text.splitlines() if '[ERROR]' in l]
        add(f'KubeJSの{kind}スクリプトにエラーがない', bool(text) and not bad, ' / '.join(bad[:3])[:600] or ('' if text else 'ログがない'))

    ng = [r for r in res if not r['ok']]
    lines = [f'# サーバーテスト結果: {len(res) - len(ng)}/{len(res)} OK', '']
    group = None
    for r in res:
        if r['group'] != group:
            group = r['group']
            lines += ['', f'## {group}', '']
        lines.append(f"- {'OK' if r['ok'] else '**NG**'} {r['name']}" + ('' if r['ok'] else f"({r['detail']})"))
    lines += ['', '## 参考の数値', ''] + [f'- {i}' for i in data['info']]
    with open(f'{srv}/report.md', 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines) + '\n')
    print('\n'.join(lines))
    sys.exit(1 if ng else 0)


if __name__ == '__main__':
    main()
