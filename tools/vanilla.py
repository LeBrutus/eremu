"""Read vanilla 1.21.1 data straight out of the Loom-provided Minecraft jar (no files copied into the repo)."""
import glob, json, os, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
_zip = None


def _jar():
    global _zip
    if _zip is None:
        pats = [os.path.join(ROOT, '.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged*/*/minecraft-merged-*.jar'),
                os.path.expanduser('~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-merged/*/minecraft-merged-*.jar')]
        jars = [j for p in pats for j in glob.glob(p) if not j.endswith('-sources.jar')]
        if not jars:
            raise SystemExit('Minecraft jar not found: run ./gradlew compileJava once so Loom downloads it.')
        _zip = zipfile.ZipFile(jars[0])
    return _zip


def data(path):
    """data('worldgen/noise_settings/overworld') -> parsed JSON of data/minecraft/<path>.json"""
    return json.loads(_jar().read('data/minecraft/%s.json' % path))


def names(prefix):
    p = 'data/minecraft/%s/' % prefix
    return sorted(n[len(p):-5] for n in _jar().namelist() if n.startswith(p) and n.endswith('.json'))


def asset_bytes(path):
    return _jar().read('assets/minecraft/%s' % path)


def data_asset(path):
    return json.loads(asset_bytes(path))
