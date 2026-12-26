"""Exercise HalfMasa's optional Voxy integration in a fresh 26.3 production client."""
import argparse
from datetime import datetime
import gzip
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
from unittest.mock import patch
import zipfile

from run_entity_render_disable_smoke import CLIPBOARD, FRAME
from run_startup_smoke import ROOT, production_command


SOURCE = r'''package io.github.halfmasa.voxysmoke;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import static io.github.halfmasa.xaerobinding.config.Configs.*;

public class VoxySmoke implements ClientModInitializer {
    static final String WORLD = "voxy-smoke";
    static int stage = -1;
    public void onInitializeClient() { stage = 0; }
    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("VOXY_SMOKE failed: " + what);
    }
    public static void frame(Minecraft mc) {
        if (stage < 0 || mc.gui.overlay() != null) return;
        try {
            if (stage == 0) {
                if (!(mc.gui.screen() instanceof TitleScreen)) return;
                check(FabricLoader.getInstance().isModLoaded("voxy") == WITH_VOXY, "mod set");
                check(VOXY_EXTERNAL_STORAGE.getBooleanValue() == MANAGED_STORAGE &&
                        VOXY_COMPACT_STORAGE.getBooleanValue() == MANAGED_STORAGE, "storage switches");
                stage = 1;
                mc.createWorldOpenFlows().createFreshLevel(WORLD,
                    new LevelSettings("Voxy smoke", GameType.SURVIVAL,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL,false,false),
                        true, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(123L,false,false), WorldPresets::createNormalWorldDimensions, mc.gui.screen());
                return;
            }
            if (stage == 2 || stage == 4) {
                if (!(mc.gui.screen() instanceof TitleScreen)) return;
                // WAIT_FOR_CACHE
                if (stage == 4) {
                    System.out.println("VOXY_SMOKE ACTIONS PASS");
                    System.out.println("VOXY_SMOKE DISCONNECTED");
                    stage = -1;
                    mc.stop();
                    return;
                }
                stage = 3;
                mc.createWorldOpenFlows().openWorld(WORLD, () -> { throw new AssertionError("Reopen failed"); });
                System.out.println("VOXY_SMOKE REOPEN " + mc.gui.screen());
                return;
            }
            if (mc.level == null || mc.player == null || mc.player.tickCount < 50) return;
            check(mc.getSingleplayerServer() != null, "integrated server");
            if (WITH_VOXY) {
                if (stage == 1 || stage == 3) {
                    exercise(mc, stage == 3);
                    stage += 10;
                }
                // TRIGGER_CACHE
                stage -= 10;
                if (stage == 1 || CHECK_ACTIONS) {
                    stage++;
                    mc.disconnect(new TitleScreen(), false);
                    return;
                }
            }
            stage = -1;
            mc.disconnectWithSavingScreen();
            System.out.println("VOXY_SMOKE DISCONNECTED");
            mc.stop();
        } catch (java.io.IOException | ReflectiveOperationException e) {
            throw new IllegalStateException("VOXY_SMOKE stage " + stage, e);
        }
    }
    // PROBE
}
'''


PROBE = r'''
    static Path firstPath;
    static long[] expected, nativeExpected;
    static final long[][] parents = new long[5][];
    static void exercise(Minecraft mc, boolean rejoined) throws java.io.IOException, ReflectiveOperationException {
        var instance = (me.cortex.voxy.client.VoxyClientInstance) me.cortex.voxy.commonImpl.VoxyCommon.getInstance();
        check(instance != null, "Voxy failed to initialize");
        Path game = mc.gameDirectory.toPath().toAbsolutePath().normalize();
        Path save = game.resolve("saves").resolve(WORLD);
        UUID id = UUID.fromString(Files.readString(save.resolve("config/halfmasa/voxy-world-id")).strip());
        Path root = instance.getStorageBasePath().toAbsolutePath().normalize();
        check(root.equals(game.resolve(".voxy/saves/singleplayer/compact-v1").resolve(id.toString())), "root " + root);
        check(!Files.exists(save.resolve("voxy")), "cache inside vanilla save");
        var engine = me.cortex.voxy.commonImpl.WorldIdentifier.ofEngineNullable(mc.level);
        check(engine != null && engine.isLive(), "active Voxy world engine");
        // Outside the loaded chunks, so ordinary terrain ingestion cannot recreate this section on reload.
        var section = me.cortex.voxy.common.world.WorldSection._createRawUntrackedUnsafeSection(0, 8192, 0, -8192);
        var nativeSection = me.cortex.voxy.common.world.WorldSection._createRawUntrackedUnsafeSection(0, 8193, 0, -8192);
        if (!rejoined) {
            firstPath = root;
            // CHECK_OPTIONS
            check(me.cortex.voxy.common.world.service.VoxelIngestService.tryAutoIngestChunk(
                    mc.level.getChunkAt(mc.player.blockPosition())), "spawn chunk ingest");
            var mapper = engine.getMapper();
            var biome = mc.level.getBiome(mc.player.blockPosition());
            long stone = mapper.getBaseId((byte)0, Blocks.STONE.defaultBlockState(), biome);
            long sand = mapper.getBaseId((byte)0, Blocks.SAND.defaultBlockState(), biome);
            long glass = mapper.getBaseId((byte)0, Blocks.GLASS.defaultBlockState(), biome);
            long[] data = section._unsafeGetRawDataArray();
            for (int y = 0; y < 32; y++) {
                long value = y < 8 ? stone : y == 8 ? sand :
                    mapper.getBaseId((byte)Math.min(15, y - 9), Blocks.WATER.defaultBlockState(), biome);
                Arrays.fill(data, y * 1024, (y + 1) * 1024, value);
            }
            data[section.getIndex(7, 15, 8)] = glass;
            section.addNonEmptyBlockCount(data.length);
            section.updateLvl0State();
            expected = data.clone();
            // A noisy, completely enclosed layer makes the compact record smaller than Voxy's native one.
            long granite = mapper.getBaseId((byte)0, Blocks.GRANITE.defaultBlockState(), biome);
            var random = new Random(123L);
            for (int y = 1; y < 7; y++)
            for (int z = 0; z < 32; z++)
            for (int x = 0; x < 32; x++) {
                if ((x & 15) == 0 || (x & 15) == 15 || (z & 15) == 0 || (z & 15) == 15) continue;
                if (random.nextInt(4) == 0) data[section.getIndex(x, y, z)] = granite;
            }
            nativeExpected = data.clone();
            var zstd = new me.cortex.voxy.common.config.compressors.ZSTDCompressor(1);
            long original = zstd.compress(me.cortex.voxy.common.world.SaveLoadSystem3.serialize(section)).size;
            engine.storage.saveSection(section);
            check(Arrays.equals(nativeExpected, data), "saving mutated live section");
            var dbField = engine.storage.getClass().getDeclaredField("database");
            dbField.setAccessible(true);
            var db = (me.cortex.voxy.common.config.storage.StorageBackend)dbField.get(engine.storage);
            var scratch = me.cortex.voxy.common.util.ThreadLocalMemoryBuffer.create(
                me.cortex.voxy.common.config.section.SectionSerializationStorage.BIGGEST_SERIALIZED_SECTION_SIZE);
            long stored = db.getSectionData(section.key, scratch).size;
            System.out.println("VOXY_SMOKE SYNTHETIC_BYTES native=" + original + " stored=" + stored);
            check(stored > 0 && stored < original, "expected smaller compact test section");
            // Force a native-format control record independent of the smaller-format selection.
            section.copyDataTo(nativeSection._unsafeGetRawDataArray());
            nativeSection.addNonEmptyBlockCount(data.length);
            nativeSection.updateLvl0State();
            db.setSectionData(nativeSection.key, zstd.compress(me.cortex.voxy.common.world.SaveLoadSystem3.serialize(nativeSection)));
            zstd.close();
            for (int level = 1; level <= 4; level++) {
                var parent = me.cortex.voxy.common.world.WorldSection._createRawUntrackedUnsafeSection(level, 8192, 0, -8192);
                long[] values = parent._unsafeGetRawDataArray();
                for (int i = 0; i < 1024; i++) {
                    int height = random.nextInt(1, 32);
                    for (int y = 0; y < 32; y++) values[1024 * y + i] = y < height ? stone : granite;
                }
                parents[level] = values.clone();
                parent._unsafeSetNonEmptyChildren((byte)(0xa0 | level));
                engine.storage.saveSection(parent);
            }
            engine.storage.flush();
            System.out.println("VOXY_SMOKE SAVED " + root);
        } else {
            check(firstPath.equals(root), "stable UUID");
            for (int level = 1; level <= 4; level++) {
                var parent = me.cortex.voxy.common.world.WorldSection._createRawUntrackedUnsafeSection(level, 8192, 0, -8192);
                check(engine.storage.loadSection(parent) == 0 && parent.getNonEmptyChildren() == (byte)(0xa0 | level)
                        && Arrays.equals(parents[level], parent._unsafeGetRawDataArray()), "lossless parent L" + level);
            }
            System.out.println("VOXY_SMOKE PARENTS PASS L1-L4");
            check(engine.storage.loadSection(section) == 0, "read stored L0");
            check(Arrays.equals(expected, section._unsafeGetRawDataArray()), "enclosed rock, sand, water, glass, biome and light");
            check(section.getNonEmptyBlockCount() == expected.length, "non-empty count");
            check(engine.storage.loadSection(nativeSection) == 0 &&
                  Arrays.equals(nativeExpected, nativeSection._unsafeGetRawDataArray()), "native fallback read");
            var keys = new HashSet<Long>();
            engine.storage.iteratePositions(0, keys::add);
            check(keys.contains(section.key) && keys.contains(nativeSection.key) && keys.size() > 2,
                    "fixture, native control and natural L0 terrain");
            System.out.println("VOXY_SMOKE RELOADED compact+native L0=" + keys.size());
        }
    }
'''


def build_probe(args, base, command, fixture):
    template = SOURCE
    if args.compare_import or args.upgrade_import or args.surface_import:
        template = (ROOT / 'scripts/java/VoxyImportProbe.java').read_text(encoding='utf-8')
    source = template.replace('CHECK_ACTIONS', str(args.actions).lower()).replace('WITH_VOXY', str(bool(args.voxy)).lower())
    source = source.replace('MANAGED_STORAGE', str(not args.predict_native).lower())
    probe = PROBE if args.voxy and not args.predict_native else (
        'static void exercise(Minecraft mc, boolean rejoined) throws java.io.IOException, ReflectiveOperationException {}')
    source = source.replace('// PROBE', probe)
    if args.benchmark:
        preview = 'if (!PredictionView.step(mc)) return;' if args.benchmark_screenshot else ''
        source = source.replace('// TRIGGER_CACHE', 'if (!PredictionBenchmark.step(mc)) return; ' + preview + ' stage = 10;')
    if args.options:
        source = source.replace('// CHECK_OPTIONS', 'VoxyOptionsProbe.run(mc);')
    if args.predict:
        source = source.replace('// TRIGGER_CACHE', 'if (!VoxyPredictionProbe.step(mc, stage == 13)) return;')
    if args.actions:
        source = (source.replace('// WAIT_FOR_CACHE', 'if (!VoxyCacheProbe.finished(mc, stage == 4)) return;')
                  .replace('// TRIGGER_CACHE', 'if (!VoxyCacheProbe.step(mc, stage == 13)) return;'))
    sources = []
    for name, body in [('VoxySmoke', source), ('FrameMixin', FRAME), ('ClipboardMixin', CLIPBOARD)]:
        path = base / (name + '.java')
        path.write_text(body.replace('entitydisablesmoke', 'voxysmoke').replace('EntityDisableSmoke', 'VoxySmoke'),
                        encoding='utf-8')
        sources.append(path)
    classes = base / 'classes'
    classes.mkdir()
    if args.benchmark:
        sources.append(ROOT / 'scripts/java/PredictionBenchmark.java')
        if args.benchmark_screenshot:
            sources.append(ROOT / 'scripts/java/PredictionView.java')
    if args.options:
        sources.append(ROOT / 'scripts/java/VoxyOptionsProbe.java')
    if args.predict:
        sources.append(ROOT / 'scripts/java/VoxyPredictionProbe.java')
        sources.append(ROOT / 'scripts/java/PredictionMeshProbe.java')
    if args.actions:
        sources.append(ROOT / 'scripts/java/VoxyCacheProbe.java')
    cp = os.pathsep.join([command[command.index('-cp') + 1], *map(str, (base / 'game/mods').glob('*.jar'))])
    subprocess.run([args.java_home / 'bin/javac.exe', '-proc:none', '-encoding', 'UTF-8', '-cp', cp,
                    '-d', classes, *sources], check=True)
    with zipfile.ZipFile(fixture, 'w', zipfile.ZIP_DEFLATED) as jar:
        for path in classes.rglob('*.class'):
            jar.write(path, path.relative_to(classes).as_posix())
        jar.writestr('fabric.mod.json', json.dumps({
            'schemaVersion': 1, 'id': 'halfmasa_voxy_test', 'version': '1.0', 'environment': 'client',
            'entrypoints': {'client': ['io.github.halfmasa.voxysmoke.VoxySmoke']}, 'mixins': ['voxy-test.json']}))
        jar.writestr('voxy-test.json', json.dumps({
            'required': True, 'package': 'io.github.halfmasa.voxysmoke.mixin', 'compatibilityLevel': 'JAVA_25',
            'client': ['FrameMixin', 'ClipboardMixin'] + (['PredictionMeshProbe'] if args.predict else []),
            'injectors': {'defaultRequire': 1}}))


def verify_import(content, game):
    if any(s not in content for s in ('Voxy import started: mode=native', 'Voxy import started: mode=compact',
                                      'Voxy import window:', 'VOXY_SMOKE IMPORT_DONE')):
        raise AssertionError('Incomplete import comparison')
    layers = re.findall(r'Voxy L(\d+): (\d+) writes, Zstd payload bytes: native=(\d+), written=(\d+), compact=(\d+)', content)
    if {int(row[0]) for row in layers} != set(range(5)):
        raise AssertionError('Missing LOD statistics')
    for row in layers:
        level, writes, native, stored, compact = map(int, row)
        if not (0 < compact <= writes and 0 < stored < native):
            raise AssertionError(f'No compact savings for L{level}: {row}')
    sizes = {}
    for mode in ('native', 'compact'):
        world = game / 'saves' / ('import-' + mode)
        uid = (world / 'config/halfmasa/voxy-world-id').read_text().strip()
        root = game / '.voxy/saves/singleplayer'
        root = (root / 'compact-v1' if mode == 'compact' else root) / uid
        if not list(root.glob('**/CURRENT')):
            raise AssertionError(f'Missing cache at {root}')
        sizes[mode] = sum(f.stat().st_size for f in root.rglob('*') if f.is_file())
    if not 0 < sizes['compact'] < sizes['native']:
        raise AssertionError(f'No on-disk savings for the import fixture: {sizes}')
    print(f'PASS import directory bytes {sizes}, reduction={1 - sizes["compact"]/sizes["native"]:.2%}')


def verify_surface_import(content):
    modes = ('native', 'compact', 'surface')
    if tuple(re.findall(r'Voxy import started: mode=(\w+)', content)) != modes:
        raise AssertionError('Expected native, compact and surface imports in order')
    if any(f'VOXY_SMOKE SURFACE_PASS {phase}' not in content for phase in ('IMPORT', 'LIVE', 'RAW', 'ROLLBACK')):
        raise AssertionError('Missing surface import, live ingestion, or storage rollback checks')
    filtered = re.findall(r'Voxy surface: (\d+) column runs, (\d+) simplified voxels, (\d+) air voxels filled', content)
    imported = re.findall(r'Voxy import surface: (\d+) air voxels filled', content)
    if len(imported) != 1 or int(imported[0]) == 0 or not filtered or imported[0] != filtered[0][2]:
        raise AssertionError('Expected the surface import to report the isolated capture count exactly once')
    if len([1 for runs, changed, air in filtered if int(runs) > 0 and 0 < int(air) <= int(changed)]) < 2:
        raise AssertionError('Expected air replacement counts during both import and live ingestion')
    sizes = {mode: int(size) for mode, size in re.findall(r'VOXY_SMOKE CLOSED_BYTES (\w+)=(\d+)', content)}
    if not 0 < sizes['surface'] < sizes['compact'] < sizes['native']:
        raise AssertionError(f'Unexpected on-disk sizes in the surface fixture: {sizes}')
    print(f'PASS surface directory bytes {sizes}, '
          f'reduction from native={1 - sizes["surface"]/sizes["native"]:.2%}, '
          f'reduction from compact={1 - sizes["surface"]/sizes["compact"]:.2%}')


def benchmark_regions(game):
    # The outer cache key is unique to the new world. Compare dimension, seed/spacing and region.
    root = game / '.voxy/halfmasa-prediction-v1'
    regions = {p.parts[-3:]: p for p in root.glob('*/*/*/*.hmp')}
    if not regions:
        raise AssertionError(f'No benchmark regions under {root}')
    return regions


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--artifact', required=True, type=Path)
    parser.add_argument('--java-home', required=True, type=Path)
    parser.add_argument('--fabric-api', required=True, type=Path)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument('--voxy', type=Path)
    mode.add_argument('--without-voxy', action='store_true')
    parser.add_argument('--sodium', type=Path)
    parser.add_argument('--reeses', type=Path)
    task = parser.add_mutually_exclusive_group()
    task.add_argument('--compare-import', action='store_true')
    task.add_argument('--surface-import', action='store_true',
                      help='Compare three imports and verify persisted pit, water, cave, building and rollback samples')
    task.add_argument('--upgrade-import', type=Path, metavar='V1_JAR',
                      help='Populate a fresh cache with the old HalfMasa build, then reimport with --artifact')
    task.add_argument('--options', action='store_true')
    task.add_argument('--predict', action='store_true', help='Exercise seed prediction, control buttons and real chunk takeover')
    task.add_argument('--benchmark', action='store_true', help='Measure fixed prediction requests in a fresh client')
    parser.add_argument('--benchmark-threads', type=int, choices=range(1, 17), default=2,
                        help='Sampling threads for the benchmark, e.g. 1 and 4 for a determinism check')
    parser.add_argument('--benchmark-screenshot', action='store_true',
                        help='Capture the Chinese HUD and a fixed view with and without predicted trees')
    parser.add_argument('--benchmark-reference', type=Path,
                        help='Compare all columns with a previous benchmark run directory')
    task.add_argument('--predict-native', action='store_true', help='Test prediction with both storage switches off')
    task.add_argument('--actions', action='store_true')
    parser.add_argument('--timeout', type=int, default=240)
    parser.add_argument('--jvm-arg', action='append', default=[])
    args = parser.parse_args()
    args.predict = args.predict or args.predict_native
    args.predict_native = args.predict_native or args.benchmark
    args.version = '26.3'
    if args.voxy and not args.sodium:
        parser.error('--voxy requires --sodium')
    if (args.benchmark or args.predict or args.options or args.actions or args.compare_import or args.upgrade_import or args.surface_import) and not args.voxy:
        parser.error('Options, cache actions and import checks require Voxy')
    args.artifact = args.artifact.resolve(strict=True)
    args.java_home = args.java_home.resolve(strict=True)
    base = ROOT / 'build/voxy-smoke' / datetime.now().strftime('%Y%m%d-%H%M%S-%f')
    print(base, flush=True)
    game = base / 'game'
    mods = game / 'mods'
    mods.mkdir(parents=True)
    for jar in (args.fabric_api, args.sodium, args.voxy, args.reeses):
        if jar:
            shutil.copy2(jar, mods)
    (game / 'config/halfmasa').mkdir(parents=True)
    (game / 'config/halfmasa/halfmasa.json').write_text(json.dumps({'Extensions': {
        key: {'enabled': not args.predict_native, 'hotkey': {'keys': ''}}
        for key in ('voxyExternalStorage', 'voxyCompactStorage')}}))
    (game / 'config/malilib.json').write_text('{}')
    if args.predict or args.benchmark:
        config = game / 'config/halfmasa/halfmasa.json'
        data = json.loads(config.read_text())
        data['Extensions'].update(voxyPrediction={'enabled': True, 'hotkey': {'keys': ''}},
                                  voxyPredictThreads=args.benchmark_threads if args.benchmark else 2, voxyPredictInterval=5)
        config.write_text(json.dumps(data))
    screenshot = args.benchmark and args.benchmark_screenshot
    (game / 'options.txt').write_text(
        'onboardAccessibility:false\nenableVsync:false\nmaxFps:45\nrenderDistance:4\nsimulationDistance:5\n'
        'pauseOnLostFocus:false\nsoundCategory_master:0.0\ntutorialStep:none\n'
        + ('guiScale:2\nlang:zh_cn\n' if screenshot else 'guiScale:1\n'))
    fixture = base / 'voxy-test.jar'
    # The shared launcher finds its cached Minecraft jars relative to Path.home().
    gradle = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle'))
    with patch.object(Path, 'home', return_value=gradle.parent if gradle.name == '.gradle' else Path.home()):
        command = production_command(args, game, fixture)
    build_probe(args, base, command, fixture)
    command[1:1] = ['-Djava.awt.headless=true', '-XX:ActiveProcessorCount=4', *args.jvm_arg]
    if screenshot:
        command.insert(1, '-Dhalfmasa.test.predictionHud=true')
        command[command.index('--width') + 1] = '960'
        command[command.index('--height') + 1] = '540'
    if args.surface_import:
        command.insert(1, '-Dhalfmasa.test.surface=true')
    if args.upgrade_import:
        # Only swap the mod copy in this run's fresh game directory, never an archive.
        seed = base / 'v1-launcher.log'
        test_jar = mods / args.artifact.name
        shutil.copy2(args.upgrade_import.resolve(strict=True), test_jar)
        with seed.open('w', encoding='utf-8') as output:
            subprocess.run([command[0], '-Dhalfmasa.test.seed=true', *command[1:]], cwd=game,
                           stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT,
                           timeout=args.timeout, creationflags=subprocess.CREATE_NO_WINDOW, check=True)
        if 'VOXY_SMOKE OLD_CACHE_SAVED' not in seed.read_text(encoding='utf-8', errors='replace'):
            raise AssertionError(f'Missing legacy import. See {seed}')
        markers = list((game / '.voxy').rglob('.halfmasa-compact-v1'))
        if len(markers) != 1 or markers[0].read_text().strip() != 'halfmasa-compact-v1':
            raise AssertionError(f'Expected a v1 compact cache, see {seed}')
        print('VOXY_SMOKE real v1 cache saved', flush=True)
        shutil.copy2(args.artifact, test_jar)
        command.insert(1, '-Dhalfmasa.test.upgrade=true')
    log = base / 'launcher.log'
    try:
        with log.open('w', encoding='utf-8') as output:
            result = subprocess.run(command, cwd=game, stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT,
                                    timeout=args.timeout, creationflags=subprocess.CREATE_NO_WINDOW)
    except subprocess.TimeoutExpired:
        result = None
    content = log.read_text(encoding='utf-8', errors='replace')
    for line in content.splitlines():
        if any(s in line for s in ('VOXY_SMOKE', 'AssertionError', 'Voxy import ', 'Voxy L', 'VOXY_OPTIONS')):
            print(line)
    if args.voxy and any(msg in content for msg in ('Voxy is unsupported on your system',
                                                    'AMD broken depth sampler detected', 'Failed to create OpenGL')):
        print(f'Voxy GPU/OpenGL unsupported, integration unverified. See {log}')
        return 2
    if result is None or result.returncode or 'VOXY_SMOKE DISCONNECTED' not in content:
        print(f'Client failed ({"timeout" if result is None else result.returncode}). See {log}')
        return 1
    if args.benchmark:
        if 'VOXY_SMOKE BENCH PASS' not in content:
            raise AssertionError(f'Benchmark incomplete. See {log}')
        if screenshot:
            shots = {p.name for p in (game / 'screenshots').glob('*.png')}
            if not {'prediction-terrain.png', 'prediction-trees.png'} <= shots or len(shots) < 3:
                raise AssertionError(f'Missing prediction screenshots: {shots}')
        regions = benchmark_regions(game)
        print('Prediction bytes', sum(p.stat().st_size for p in regions.values()))
        if args.benchmark_reference:
            reference = benchmark_regions(args.benchmark_reference / 'game')
            if regions.keys() != reference.keys():
                raise AssertionError('Benchmark region coverage changed')
            for key, path in regions.items():
                if gzip.decompress(path.read_bytes()) != gzip.decompress(reference[key].read_bytes()):
                    raise AssertionError(f'Prediction mismatch in {key}')
            print(f'PASS matching samples from {len(regions)} regions')
        return 0
    if args.actions and 'VOXY_SMOKE ACTIONS PASS' not in content:
        print(f'Cache actions probe missing. See {log}')
        return 1
    if args.predict and ('VOXY_SMOKE PREDICTION PASS' not in content or
                         any(tag in content for tag in ('Voxy prediction failed', 'Cannot load predicted Voxy region'))):
        print(f'Prediction verification failed. See {log}')
        return 1
    if args.predict:
        world = game / 'saves/voxy-smoke'
        # The overworld test circle at (768, -768) fits entirely in region (1, -2),
        # beyond the test world's spawn and view distance.
        predictions = game / '.voxy/halfmasa-prediction-v1'
        terrain = world / 'dimensions/minecraft/overworld/region'
        if (not any(terrain.glob('*.mca')) or (terrain / 'r.1.-2.mca').exists() or
                not any(p.stat().st_size for p in predictions.glob('*/overworld/*/r.1.-2.hmp'))):
            raise AssertionError(f'Expected prediction-only terrain outside spawn. See {log}')
        if args.predict_native:
            if (not any((world / 'voxy').rglob('CURRENT')) or (world / 'config/halfmasa/voxy-world-id').exists()
                    or (game / '.voxy/saves/singleplayer').exists()):
                raise AssertionError(f'Expected original in-world Voxy storage. See {log}')
            print('PASS: prediction and reload with original Voxy storage')
            return 0
    if args.options and 'VOXY_SMOKE OPTIONS PASS ' + ('Reese' if args.reeses else 'Sodium') not in content:
        print(f'Options probe missing. See {log}')
        return 1
    if args.upgrade_import:
        rows = {(phase, int(level)): (int(total), int(compact), int(size)) for phase, level, total, compact, size
                in re.findall(r'VOXY_SMOKE (PRE|POST) L(\d) total=(\d+) compact=(\d+) bytes=(\d+)', content)}
        if rows['PRE', 0][1] == 0 or markers[0].read_text().strip() != 'halfmasa-compact-v2':
            raise AssertionError('Missing compact L0 or marker upgrade')
        for level in range(1, 5):
            original, converted = rows['PRE', level], rows['POST', level]
            if not (original[0] > 0 and original[1] == 0 and converted[0] >= original[0]
                    and converted[1] > 0 and converted[2] < original[2]):
                print(f'Unconverted parent layer L{level}: {original} -> {converted}. See {log}')
                return 1
        print('PASS existing native parent records compacted by re-import')
        return 0
    if args.surface_import:
        verify_surface_import(content)
        return 0
    if args.compare_import:
        verify_import(content, game)
        return 0
    if args.voxy:
        databases = list(game.glob('.voxy/saves/singleplayer/compact-v1/*/*/storage/halfmasa-v1'))
        if ('VOXY_SMOKE PARENTS PASS' not in content or 'VOXY_SMOKE RELOADED' not in content or not any((db / 'CURRENT').is_file() and
                any(p.stat().st_size > 0 for ext in ('*.sst', '*.log') for p in db.glob(ext)) for db in databases)):
            print(f'Missing compact database or reload confirmation. See {log}')
            return 1
    elif (game / '.voxy').exists() or (game / 'saves/voxy-smoke/config/halfmasa/voxy-world-id').exists():
        print('Voxy paths created in the absence of Voxy')
        return 1
    print('PASS: ' + ('compact Voxy storage and reload' if args.voxy else 'optional dependency absent'))
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
