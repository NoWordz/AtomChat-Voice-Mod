"""Start isolated offline clients using PCL game assets and installed libraries."""
from verify import INSTANCES, ROOT, MC, one, jars
from pathlib import Path
import json, os, shutil, subprocess, sys, time
from string import Template


def libraries(meta):
    found = {}
    for entry in meta['libraries']:
        rules = entry.get('rules', [])
        allowed = not rules
        for rule in rules:
            if rule.get('os', {}).get('name', 'windows') == 'windows':
                allowed = rule['action'] == 'allow'
        if not allowed: continue
        group, name, version, *suffix = entry['name'].split(':')
        if suffix and suffix[0].startswith('natives-') and suffix[0] != 'natives-windows': continue
        rel = entry.get('downloads', {}).get('artifact', {}).get('path')
        if not rel: rel = '/'.join([group.replace('.', '/'), name, version, '-'.join([name,version,*suffix])+'.jar'])
        path = MC/'libraries'/rel
        if not path.is_file(): raise FileNotFoundError(path)
        found[group,name,*suffix] = path
    return list(found.values())


def launch(target):
    instance = one((MC/'versions').glob(INSTANCES[target]))
    meta = json.loads((instance/(instance.name+'.json')).read_text(encoding='utf-8-sig'))
    cp = libraries(meta) + [instance/(instance.name+'.jar')]
    root = ROOT/'build/clients'/target
    mods = root/'mods'
    mods.mkdir(exist_ok=True,parents=True)
    needed = [jars(target),one((ROOT/'platforms'/target/'build/libs').glob('*-v0.3.0.jar')),
              one((instance/'mods').glob('atomlib-*.jar*'))]
    if target.endswith('fabric'): needed.append(one((instance/'mods').glob('fabric-api-*.jar')))
    for path in needed: shutil.copyfile(path, mods/path.name.removesuffix('.disabled'))
    native = root/'native'
    native.mkdir(exist_ok=True)
    values = dict(natives_directory=native.as_posix(),launcher_name='VoiceTest',launcher_version='1',
        classpath=os.pathsep.join(p.as_posix() for p in cp),classpath_separator=os.pathsep,
        version_name=instance.name,library_directory=(MC/'libraries').as_posix(),auth_player_name='VoiceTest',
        assets_root=(MC/'assets').as_posix(),assets_index_name=meta['assetIndex']['id'],game_directory=root.as_posix(),
        auth_uuid='22222222222242228222222222222222',auth_access_token='0',clientid='0',auth_xuid='0',
        version_type='release',user_type='legacy',primary_jar_name=cp[-1].name)
    def args(section):
        return [Template(x).substitute(values) for x in meta['arguments'][section] if isinstance(x,str)]
    jdk = {17:'C:/Program Files/Java/jdk-17.0.18',21:'C:/Program Files/Microsoft/jdk-21.0.8.9-hotspot',25:os.environ['JAVA_HOME']}[meta['javaVersion']['majorVersion']]
    cmd = ['-Xmx2G',*args('jvm'),meta['mainClass'],*args('game'),'--width','854','--height','480']
    (root/'manifest.mf').write_text('Premain-Class: PanelProbe'+chr(10),encoding='ascii')
    subprocess.run(['javac','--release','17','-d',root,ROOT/'tools/PanelProbe.java'],cwd=root,check=True)
    subprocess.run(['jar','cfm','probe.jar','manifest.mf','PanelProbe.class'],cwd=root,check=True)
    trigger = root/('ready-'+str(time.time_ns()))
    cmd.insert(0, '-javaagent:probe.jar='+trigger.name)
    log = root/'game.log'
    with log.open('wb') as out:
        proc = subprocess.Popen([Path(jdk)/'bin/java.exe', *cmd],cwd=root,stdout=out,stderr=subprocess.STDOUT)
        try:
            for _ in range(150):
                if proc.poll() is not None: raise RuntimeError(f'client exited {proc.returncode}')
                s = log.read_text(encoding='utf8',errors='replace')
                if 'PANEL_TEST_FAILED' in s or 'Crash Report' in s: raise RuntimeError(log)
                if not trigger.exists() and all(marker in s for marker in ['Voice client ready:', 'Voice relay registered','Created:']):
                    trigger.touch()
                if 'PANEL_TEST_PASS Render thread' in s:
                    print(target, 'loaded, panel and gain PASS', flush=True)
                    return
                time.sleep(1)
            raise TimeoutError('missing registration or atlas startup markers')
        finally:
            if proc.poll() is None:
                proc.terminate()
                proc.wait(timeout=20)

if __name__ == '__main__':
    failed = []
    for target in sys.argv[1:] or INSTANCES:
        try: launch(target)
        except Exception as e:
            failed.append(target)
            print(target, repr(e), flush=True)
    if failed: sys.exit('Failed: '+str(failed))
