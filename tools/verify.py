"""Build and exercise each Voice jar against its own installed AtomChat API."""
import json, os, subprocess, sys, zipfile, tomllib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
AC = ROOT.with_name('AtomChat-Main')
MC = Path('D:/Myworld/.minecraft')
CACHE = Path.home()/'.gradle'
INSTANCES = dict(zip(('1.21.1-neoforge','1.20.1-fabric','1.21.1-fabric','1.20.1-forge','1.21.11-fabric','26.1.2-fabric','26.2-fabric','26.3-fabric'),
                     ('NeoForge','1.20.1-BBS','1.21.1-CCB','1.20.1-main','自然之需*','26.1.2-AtomChat-Fabric','26.2-Fabric 0.20.1','26.3-Fabric 0.19.5')))

def one(paths):
    value, = paths
    return value

def jars(target):
    ac = one((AC/'platforms'/target/'build/atomlib-consumer/libs').glob('*-v1.2.3.jar'))
    with zipfile.ZipFile(ac) as jar:
        for name in ['api/LiveChannel','api/ui/NavigationUi$Panel','AddonPanelScreen']:
            jar.getinfo('com/atom/chat/'+name+'.class')
        assert b'label' in jar.read('com/atom/chat/AddonPanelScreen.class'), 'Stale panel'
    return ac

def verify(target):
    host = jars(target)
    gradle = one(CACHE.glob('wrapper/dists/gradle-9.6.0-bin/*/*/bin/gradle.bat'))
    args = [gradle, '--offline', '-Ptarget='+target, '-PatomchatApi='+str(host), '-PaudioDir=build', 'jar']
    if target.endswith('fabric'):
        loader = one(sorted((MC/'libraries/net/fabricmc/fabric-loader/0.20.1').glob('fabric-loader-0.20.1.jar')))
        args.append('-PloaderJar='+str(loader))
    subprocess.run(args, cwd=ROOT, check=True)
    voice = one((ROOT/'platforms'/target/'build/libs').glob('*-v0.3.0.jar'))
    with zipfile.ZipFile(voice) as jar:
        repo = 'https://github.com/NoWordz/AtomChat-Voice-Mod'
        if target.endswith('fabric'):
            contact = json.loads(jar.read('fabric.mod.json'))['contact']
            assert (contact['sources'], contact['issues']) == (repo, repo+'/issues')
        else:
            name = 'neoforge.mods.toml' if target.endswith('neoforge') else 'mods.toml'
            meta = tomllib.loads(jar.read('META-INF/'+name).decode())
            assert (meta['mods'][0]['displayURL'], meta['issueTrackerURL']) == (repo, repo+'/issues')
        icon = 'assets/atomchatvoice/icon.png'
        assert jar.read(icon) == (ROOT/'shared/src/main/resources'/icon).read_bytes()
        en, zh = [json.loads(jar.read('assets/atomchatvoice/lang/'+lang+'.json')) for lang in ('en_us','zh_cn')]
        assert en.keys() == zh.keys() and 'atomchatvoice.gain' in zh
        assert zh['key.atomchatvoice.settings'] == '打开语音设置'
    tmp = ROOT/'build/check'/target
    (tmp/'build').mkdir(parents=True,exist_ok=True)
    deps = [one(CACHE.glob('caches/modules-2/files-2.1/io.github.humbleui/*/*/*/'+name+'.jar')) for name in ['skija-shared-0.143.18','skija-windows-x64-0.143.18','types-0.2.0']]
    cp = os.pathsep.join(map(str,[voice,host,*deps,tmp]))
    tests = sorted((ROOT/'shared/src/test').rglob('*Test.java'))
    subprocess.run(['javac','-encoding','UTF-8','-cp',cp,'-d',tmp,*tests],cwd=tmp,check=True)
    for test in tests:
        test_cp = cp
        if test.stem == 'MonitorTest':
            provider = tmp/'sound/META-INF/services/javax.sound.sampled.spi.MixerProvider'
            provider.parent.mkdir(parents=True, exist_ok=True)
            provider.write_text('com.niuqu.atomchatvoice.MonitorTest', encoding='ascii')
            test_cp += os.pathsep + str(tmp/'sound')
        subprocess.run(['java','-ea','-cp',test_cp,'com.niuqu.atomchatvoice.'+test.stem],cwd=tmp,check=True,timeout=60)
        print(target, test.stem, 'PASS', flush=True)

if __name__ == '__main__':
    failed = []
    for target in sys.argv[1:] or INSTANCES:
        try: verify(target)
        except Exception as error:
            print(target, error, flush=True)
            failed.append(target)
    if failed: sys.exit('Failed: '+str(failed))
