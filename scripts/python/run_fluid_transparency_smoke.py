"""1.21.x production client test. Run once without Sodium and once per Sodium build.

Use --version <MC> --artifact <remapped jar> --java-home <JDK> [--sodium <Fabric jar>].
Requires Pillow, NumPy, the project's Loom caches and run_startup_smoke's
production launcher. Its cache root is %USERPROFILE%/.gradle. When using
D:/.gradle, set USERPROFILE to D:/ in the test process.
"""
from pathlib import Path
from datetime import datetime
import argparse, os, subprocess, shutil, zipfile, json, re
import run_startup_smoke as startup

ROOT = startup.ROOT
MIXIN = r'''
package io.github.halfmasa.smoke;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class FluidFrame {
    @Inject(method="method_1523", at=@At("TAIL"), remap=false)
    private void frame(CallbackInfo ci) throws Exception {
        io.github.halfmasa.fixture.FluidFixture.frame((Minecraft)(Object)this);
    }
}
'''
FIXTURE = r'''
package io.github.halfmasa.fixture;

import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.feature.FluidTransparency;

public final class FluidFixture {
    static int stage = -2;
    static long next;
    static volatile boolean ready;
    static boolean capturing;
    static volatile boolean saved;
    static final String[] names = {"off","zero","half","full","water","lava","restore",
                                   "waterFog","waterClear","lavaFog","lavaClear"};

    static void prepare(Minecraft mc, int step) {
        Configs.FLUID_TRANSPARENCY.setBooleanValue(step != 0 && step != 6);
        Configs.WATER_TRANSPARENCY_ENABLED.setBooleanValue(step != 5);
        Configs.LAVA_TRANSPARENCY_ENABLED.setBooleanValue(step != 4);
        Configs.FLUID_TRANSPARENCY_INSIDE.setBooleanValue(step != 7 && step != 9);
        int amount = step == 1 ? 0 : step == 2 ? 50 : 100;
        Configs.WATER_TRANSPARENCY.setIntegerValue(amount);
        Configs.LAVA_TRANSPARENCY.setIntegerValue(amount);
        if (step == 7 || step == 9) {
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                p.teleportTo(step == 7 ? 5.5 : 11.5, 179, 6.5);
            });
        }
        next = System.nanoTime() + (step == 0 ? 5500L : 2500L) * 1000000L;
    }

    public static void frame(Minecraft mc) throws Exception {
        if (stage == -2) {
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
            stage++;
            mc.options.hideGui = true;
            mc.createWorldOpenFlows().createFreshLevel("fluid", new LevelSettings("Fluid",GameType.CREATIVE,
                false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                new WorldOptions(123L,false,false),WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        if (mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        if (stage == -1) {
            stage++;
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var world = server.overworld();
                world.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
                world.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(0,server);
                world.setDayTime(6000);
                for(int y=178;y<=181;y++) for(int x=2;x<=14;x++) for(int z=4;z<=13;z++) {
                    boolean wall = x==2 || x==8 || x==14 || z==4 || z==13;
                    var block = wall || y==178 ? ((x+z+y)%2==0 ? Blocks.WHITE_CONCRETE : Blocks.BLACK_CONCRETE)
                                              : (x<8 ? Blocks.WATER : Blocks.LAVA);
                    world.setBlock(new BlockPos(x,y,z),block.defaultBlockState(),2);
                }
                world.setBlockAndUpdate(new BlockPos(8,186,1), Blocks.STONE.defaultBlockState());
                var player = server.getPlayerList().getPlayers().getFirst();
                player.teleportTo(8.5,187,1.5);
                ready = true;
            });
            return;
        }
        if (!ready || stage >= names.length) return;
        mc.player.setYRot(0);
        mc.player.setXRot(stage < 7 ? 45 : 5);
        if (capturing) {
            if (!saved) return;
            capturing = saved = false;
            if (++stage == names.length) {
                System.out.println("FLUID_COMPLETE");
                mc.stop();
            } else prepare(mc,stage);
            return;
        }
        if (next==0) {prepare(mc,stage); return;}
        if (System.nanoTime()<next) return;
        var factor = FluidTransparency.class.getMethod("factor",net.minecraft.world.level.material.FluidState.class);
        int water = (int)factor.invoke(null,Blocks.WATER.defaultBlockState().getFluidState());
        int lava = (int)factor.invoke(null,Blocks.LAVA.defaultBlockState().getFluidState());
        System.out.println("FLUID_SAMPLE "+names[stage]+" "+water+" "+lava+" "+mc.player.position()
                +" "+mc.gameRenderer.getMainCamera().getFluidInCamera());
        capturing = true;
        File target = new File(mc.gameDirectory,names[stage]+".png");
        CAPTURE
    }
}
'''

def fixture(version):
    patch = int(version.split('.')[-1])
    source = FIXTURE
    if patch >= 3:
        source = source.replace('new GameRules()', 'new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures())')
        source = source.replace('createNormalWorldDimensions', 'createFlatWorldDimensions')
    if patch >= 11:
        source = source.replace('import net.minecraft.world.level.*;',
                                'import net.minecraft.world.level.*;\nimport net.minecraft.world.level.gamerules.GameRules;')
        source = source.replace('getRule(GameRules.RULE_DAYLIGHT).set(false,server)', 'set(GameRules.ADVANCE_TIME,false,server)')
        source = source.replace('getRule(GameRules.RULE_RANDOMTICKING).set(0,server)', 'set(GameRules.RANDOM_TICK_SPEED,0,server)')
    capture = 'try(var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(target); saved = true; }'
    if patch >= 5:
        capture = '''Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(target);
                saved = true;
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });'''
    return source.replace('CAPTURE', capture)


def verify(game, output):
    from PIL import Image
    import numpy as np

    factors = {n: (int(w), int(l)) for n,w,l in re.findall(r'FLUID_SAMPLE (\w+) (\d+) (\d+)',output)}
    expected = {'off':(10000,10000), 'zero':(10000,10000), 'half':(5750,5500),
                'full':(1500,1000), 'water':(1500,10000), 'lava':(10000,1000), 'restore':(10000,10000)}
    checks = {name: factors.get(name)==values for name,values in expected.items()}
    def pixels(name):
        with Image.open(game/(name+'.png')) as im:
            return np.asarray(im.convert('RGB'),dtype=float)
    frames = {name:pixels(name) for name in expected}
    stats = {}
    # Fixed viewpoint looking south, lava on the left and water on the right.
    # Average across many texels to account for animated fluid sprites.
    for fluid, left in [('lava',240), ('water',450)]:
        def mean(frame):
            return frame[210:320,left:left+90].mean(axis=(0,1))
        base = mean(frames['off'])
        diffs = {name:round(float(np.linalg.norm(mean(frame)-base)),2) for name,frame in frames.items()}
        stats[fluid] = diffs
        other = 'water' if fluid=='lava' else 'lava'
        noise = max(diffs[k] for k in ['zero','restore',other])
        checks[fluid+'_pixels'] = (noise < diffs['half'] < diffs['full'] and
                                   diffs['half'] > 5 and abs(diffs[fluid]-diffs['full']) < diffs['half'])
        inside = [fluid+'Fog',fluid+'Clear']
        change = float(np.abs(pixels(inside[0])-pixels(inside[1])).mean())
        stats[fluid+'_inside'] = round(change,2)
        checks[fluid+'_inside'] = change > 2 and all(re.search('FLUID_SAMPLE '+n+' .* '+fluid.upper(),output) is not None for n in inside)
    return {'passed':all(checks.values()), 'checks':checks, 'factors':factors, 'pixel_changes':stats}

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--artifact', required=True, type=Path)
    parser.add_argument('--java-home', required=True, type=Path)
    parser.add_argument('--sodium', type=Path)
    parser.add_argument('--version', default='1.21.1', choices=[v for v in json.loads(
        (ROOT/'settings.json').read_text())['versions'] if v.startswith('1.21.')])
    args = parser.parse_args()
    args.artifact = args.artifact.resolve(strict=True)
    directory = ROOT / 'build/fluid-tests' / datetime.now().strftime('%Y%m%d-%H%M%S-%f')
    print(directory, flush=True)
    game = directory / 'game'
    mods = game / 'mods'
    mods.mkdir(parents=True)
    (game/'config').mkdir()
    (game/'config/malilib.json').write_text('{}')
    (game/'options.txt').write_text('onboardAccessibility:false\nenableVsync:false\nmaxFps:45\nrenderDistance:3\nsimulationDistance:5\npauseOnLostFocus:false\nsoundCategory_master:0.0\nguiScale:1\ntutorialStep:none\nparticles:2\n')
    cache = Path.home()/'.gradle/caches'
    def lib(coordinate):
        return next(p for p in (cache/'modules-2/files-2.1'/coordinate).glob('*/*.jar')
                    if not p.name.endswith(('-sources.jar','-javadoc.jar')))
    api_versions = dict(re.findall(r"'([\d.]+)': '([^']+)'", (ROOT/'common.gradle').read_text(encoding='utf8')))
    shutil.copy2(lib('net.fabricmc.fabric-api/fabric-api/'+api_versions[args.version]),mods)
    if args.sodium:
        shutil.copy2(args.sodium,mods)
    probe = directory/'probe.jar'
    command = startup.production_command(args,game,probe)
    command[command.index('--width')+1] = '800'
    command[command.index('--height')+1] = '500'
    # Use vanilla named classes. Project-local merged jars can carry extra Fabric interfaces.
    named = next(p for p in (cache/'fabric-loom/minecraftMaven/net/minecraft/minecraft-merged').rglob(f'minecraft-merged-{args.version}-loom.*.jar')
                 if not p.name.endswith('-sources.jar'))
    mappings = cache/'fabric-loom'/args.version/named.parent.name.split('-',1)[1]/'mappings.tiny'
    cp = [named,args.artifact,*mods.glob('*.jar'),*command[command.index('-cp')+1].split(os.pathsep)[1:]]
    sources = []
    for name, body in [('FluidFrame',MIXIN),('FluidFixture',fixture(args.version)),('ClipboardSmokeMixin',startup.CLIPBOARD_SOURCE)]:
        source = directory/(name+'.java')
        source.write_text(body,encoding='utf8')
        sources.append(source)
    classes = directory/'classes'
    subprocess.run([args.java_home/'bin/javac.exe','--release','21','-proc:none','-cp',os.pathsep.join(map(str,cp)),
                    '-d',classes,*sources],check=True)
    with zipfile.ZipFile(directory/'named.jar','w') as jar:
        for p in classes.rglob('*.class'):
            jar.write(p,p.relative_to(classes).as_posix())
    remapper = [lib('net.fabricmc/tiny-remapper/0.15.0'),lib('net.fabricmc/mapping-io/0.8.0'),
                *(lib('org.ow2.asm/'+name+'/9.10.1') for name in ('asm','asm-tree','asm-commons','asm-util','asm-analysis'))]
    subprocess.run([command[0],'-cp',os.pathsep.join(map(str,remapper)),'net.fabricmc.tinyremapper.Main',
                    directory/'named.jar',probe,mappings,'named','intermediary',named],check=True)
    with zipfile.ZipFile(probe,'a') as jar:
        jar.writestr('fabric.mod.json',json.dumps({'schemaVersion':1,'id':'fluid_test','version':'1.0',
            'environment':'client','mixins':['fluid-test.mixins.json']}))
        jar.writestr('fluid-test.mixins.json',json.dumps({'required':True,'package':'io.github.halfmasa.smoke',
            'compatibilityLevel':'JAVA_21','client':['FluidFrame','ClipboardSmokeMixin'],'injectors':{'defaultRequire':1}}))
    log = directory/'launcher.log'
    with log.open('w') as out:
        result = subprocess.run(command,cwd=directory,stdin=subprocess.DEVNULL,stdout=out,stderr=subprocess.STDOUT,
                                timeout=420,creationflags=subprocess.CREATE_NO_WINDOW)
    output = log.read_text(encoding='utf8',errors='replace')
    for line in output.splitlines():
        if 'FLUID_' in line:
            print(line)
    if result.returncode or 'FLUID_COMPLETE' not in output:
        print(output[-2500:])
        return 1
    report = verify(game, output)
    report.update(version=args.version,artifact=str(args.artifact),sodium=str(args.sodium) if args.sodium else None)
    (directory/'report.json').write_text(json.dumps(report,indent=2,ensure_ascii=False),encoding='utf8')
    print(report)
    return 0 if report['passed'] else 1

if __name__ == '__main__':
    raise SystemExit(main())
