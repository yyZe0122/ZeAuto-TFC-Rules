"""Compile ZeAuto_TFC Rules against installed Minecraft and NeoForge files."""

import argparse
import fnmatch
import os
import subprocess
import tempfile
import tomllib
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
RESOURCES = ROOT / 'src/main/resources'
LICENSES = {
    'META-INF/LICENSE': ROOT / 'LICENSE',
    'META-INF/licenses/EUPL-1.2.txt': ROOT / 'EUPL-1.2.txt',
    'META-INF/licenses/THIRD-PARTY-NOTICES.txt': ROOT / 'THIRD-PARTY-NOTICES.txt',
}
ZIP_TIMESTAMP = (2026, 11, 26, 0, 0, 0)


def find_jar(folder, pattern):
    matches = sorted(folder.glob(pattern))
    if len(matches) != 1:
        raise ValueError(f'Expected one {pattern} JAR in {folder}, found {len(matches)}')
    return matches[0]


def extract_embedded(source, output, pattern):
    output = output / source.stem
    output.mkdir(parents=True, exist_ok=True)
    extracted = []
    with zipfile.ZipFile(source) as jar:
        for name in sorted(jar.namelist()):
            filename = Path(name).name
            if name.startswith('META-INF/jarjar/') and fnmatch.fnmatchcase(filename, pattern):
                target = output / filename
                target.write_bytes(jar.read(name))
                extracted.append(target)
    if not extracted:
        raise ValueError(f'{source} has no embedded {pattern} JAR')
    return extracted


def write_entry(jar, name, contents):
    entry = zipfile.ZipInfo(name, ZIP_TIMESTAMP)
    entry.compress_type = zipfile.ZIP_DEFLATED
    entry.create_system = 3
    entry.external_attr = 0o100644 << 16
    jar.writestr(entry, contents)


def quote_javac_arg(value):
    return '"' + value.replace('\\', '\\\\').replace('"', '\\"') + '"'


def build(*, client_libs, client_mods, server_libs, server_mods, output, javac='javac'):
    """Build a JAR and return its metadata and input paths for the build receipt."""
    client_libs, client_mods, server_libs, server_mods, output = (
        Path(path).resolve() for path in (client_libs, client_mods, server_libs, server_mods, output))
    metadata = tomllib.loads((RESOURCES / 'META-INF/neoforge.mods.toml').read_text(encoding='utf-8'))
    mod = metadata['mods'][0]
    versions = {row['modId']: row['versionRange'].strip('[]') for row in metadata['dependencies'][mod['modId']]}
    neoforge, minecraft = versions['neoforge'], versions['minecraft']

    neo_dir = f'net/neoforged/neoforge/{neoforge}'
    server_neo = find_jar(server_libs / neo_dir, f'neoforge-{neoforge}-universal.jar')
    client_neo = find_jar(client_libs / neo_dir, f'neoforge-{neoforge}-client.jar')
    client_mc = find_jar(client_libs / 'net/minecraft/client', f'{minecraft}-*/*-srg.jar')
    jei = find_jar(client_mods, 'jei-*.jar')
    world_map = find_jar(client_mods, 'xaeroworldmap-*.jar')
    minimap = find_jar(client_mods, 'xaerominimap-*.jar')
    sodium = find_jar(client_mods, 'sodium-neoforge-*.jar')
    create = find_jar(server_mods, 'create-1.*.jar')
    libraries = sorted(server_libs.rglob('*.jar'))
    mods = sorted(path for path in server_mods.glob('*.jar') if not path.name.startswith('mc-mod-rules-'))
    glfw = find_jar(client_libs / 'org/lwjgl/lwjgl-glfw/3.3.3', 'lwjgl-glfw-3.3.3.jar')
    client_libraries = [glfw, *sorted((client_libs / 'org/joml').rglob('*.jar'))]
    compile_inputs = list(dict.fromkeys([
        client_neo, client_mc, jei, world_map, minimap, sodium, server_neo, create, *libraries, *mods, *client_libraries]))

    sources = sorted((ROOT / 'src/main/java').rglob('*.java'))
    resources = sorted(path for path in RESOURCES.rglob('*') if path.is_file())
    source_files = sorted([Path(__file__).resolve(), *sources, *resources, *LICENSES.values()])

    output.mkdir(parents=True, exist_ok=True)
    artifact = output / f'mc-mod-rules-{mod["version"]}.jar'
    with tempfile.TemporaryDirectory(prefix='rules-build-', dir=output) as temporary:
        work = Path(temporary)
        classes = work / 'classes'
        embedded = work / 'embedded'
        xaero_lib = extract_embedded(world_map, embedded, 'xaerolib-*.jar')
        sodium_api = extract_embedded(sodium, embedded, '*-mod.jar')
        # Quarry's block entity inherits Create's bundled Ponder and Registrate interfaces.
        create_libs = extract_embedded(create, embedded, '*.jar')
        mixinextras = extract_embedded(server_neo, embedded, 'mixinextras-neoforge-*.jar')
        classpath = [client_neo, client_mc, jei, world_map, minimap, *xaero_lib, *sodium_api,
                     *libraries, *mods, *create_libs, *mixinextras, *client_libraries]
        args = ['--release', '21', '-proc:none', '-encoding', 'UTF-8', '-g',
                '-classpath', os.pathsep.join(path.as_posix() for path in classpath),
                '-d', classes.as_posix(), *[path.as_posix() for path in sources]]
        argfile = work / 'javac.args'
        argfile.write_text('\n'.join(quote_javac_arg(arg) for arg in args), encoding='utf-8')
        subprocess.run([os.fspath(javac), '@' + str(argfile)], check=True)

        class_files = sorted(classes.rglob('*.class'))
        if not class_files:
            raise ValueError('javac produced no class files')
        candidate = work / artifact.name
        with zipfile.ZipFile(candidate, 'w') as jar:
            manifest = (f'Manifest-Version: 1.0\r\nImplementation-Title: {mod["displayName"]}\r\n'
                        f'Implementation-Version: {mod["version"]}\r\n\r\n')
            write_entry(jar, 'META-INF/MANIFEST.MF', manifest.encode('utf-8'))
            for folder, files in ((classes, class_files), (RESOURCES, resources)):
                for path in files:
                    write_entry(jar, path.relative_to(folder).as_posix(), path.read_bytes())
            for name, path in LICENSES.items():
                write_entry(jar, name, path.read_bytes())
        with zipfile.ZipFile(candidate) as jar:
            broken = jar.testzip()
            if broken is not None:
                raise ValueError(f'{candidate}: invalid JAR entry {broken}')
        candidate.replace(artifact)
    return artifact, metadata, len(sources), source_files, compile_inputs


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--client-libs', type=Path, required=True, help='NeoForge client libraries directory')
    cli.add_argument('--client-mods', type=Path, required=True, help='Client mods directory')
    cli.add_argument('--server-libs', type=Path, required=True, help='NeoForge server libraries directory')
    cli.add_argument('--server-mods', type=Path, required=True, help='Server mods directory')
    cli.add_argument('--output', type=Path, required=True, help='Directory for the built JAR')
    cli.add_argument('--javac', default='javac', help='JDK 21 compiler, defaulting to javac on PATH')
    artifact, _, count, _, _ = build(**vars(cli.parse_args()))
    print(f'Compiled {count} Java files into {artifact}')


if __name__ == '__main__':
    main()
