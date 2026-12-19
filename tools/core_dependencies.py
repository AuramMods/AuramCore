"""Select split mods for disposable fixtures, including pre-split Core baselines."""
import tomllib
import zipfile


SPLIT_MODS = {'auramatmos': 'AuramAtmos-', 'auraminterface': 'AuramInterface-', 'auramatlas': 'AuramAtlas-', 'aurameconomy': 'AuramEconomy-', 'auramindex': 'AuramIndex-', 'auramterrain': 'AuramTerrain-', 'aurampatches': 'AuramPatches-', 'auramchaos': 'AuramChaos-', 'auramprogression': 'AuramProgression-', 'auramtechprogression': 'AuramTechProgression-', 'aurammagicprogression': 'AuramMagicProgression-', 'auramadventureprogression': 'AuramAdventureProgression-', 'auramorigins': 'AuramOrigins-', 'auramlaunch': 'AuramLaunch-', 'auramrender': 'AuramRender-'}


def required_splits(artifact):
    with zipfile.ZipFile(artifact) as archive:
        metadata = tomllib.loads(archive.read('META-INF/mods.toml').decode())
    return {dep['modId'] for dep in metadata['dependencies']['auram']
            if dep['mandatory'] and dep['modId'] in SPLIT_MODS}


def excluded_prefixes(artifact):
    unused = SPLIT_MODS.keys() - required_splits(artifact)
    return ('AuramCore-', 'Auram.jar', *(SPLIT_MODS[mod] for mod in unused))
