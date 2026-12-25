"""Isolated 26.3 preset and sky/block lighting integration checks."""
import os
from pathlib import Path
import sys

import run_picker_groups_smoke as groups
import run_better_multiplayer_smoke as harness

SOURCE = groups.SOURCE.split('public final class')[0] + """
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.util.LightCoordsUtil;
import io.github.halfmasa.xaerobinding.feature.renderfilter.FilteredLighting;
import io.github.halfmasa.xaerobinding.config.BlockRenderListMode;
public final class MultiplayerSmoke implements ClientModInitializer {
 static MultiplayerSmoke instance;
 int stage,frames,day;
 long since;
 GuiBase s;
 BlockPos sample;
 public void onInitializeClient(){instance=this;}
 public static void frame(Minecraft mc){if(instance!=null)instance.tick(mc);}
 void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);System.out.println("MULTIPLAYER_CHECK "+msg);}
 void click(int x,int y){var e=new MouseButtonEvent(x,y,new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));s.mouseClicked(e,false);s.mouseReleased(e);}
 void time(Minecraft mc,String value){
  var server=mc.getSingleplayerServer();
  server.execute(()->server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"time set "+value));
 }
 void tick(Minecraft mc){try{
  if(mc.gui.overlay()!=null||++frames<10)return;
  if(stage>=7&&(mc.player==null||mc.level==null||mc.level.getGameTime()<since+30))return;
  var list=Configs.BLOCK_RENDER_WHITELIST;
  switch(stage){
   case 0 -> {
    if(!(mc.gui.screen() instanceof TitleScreen))return;
    check(Configs.BLOCK_RENDER_KEEP_LIGHT.getBooleanValue(),"lighting default");
    check(io.github.halfmasa.xaerobinding.gui.HalfMasaConfigExpansionProvider.getBuiltInGroupTemplates().toString().contains("blockRenderKeepLight"),"lighting child");
    list.setStrings(List.of("minecraft:chest"));
    GuiBase.openGui(new GuiStringListEdit(list,new HalfMasaConfigScreen(),null,mc.gui.screen()));
    s=(GuiBase)mc.gui.screen();
   }
   case 1 -> click(375,55);
   case 2 -> {
    net.minecraft.client.Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{try{image.writeToFile(mc.gameDirectory.toPath().resolve("presets.png"));}catch(Exception e){throw new RuntimeException(e);}finally{image.close();}});
    click(490,79);
   }
   case 3 -> click(375,55);
   case 4 -> click(490,79);
   case 5 -> s.keyPressed(new KeyEvent(ScanCodes.SCAN_ESCAPE,0,0));
   case 6 -> {
    s.keyPressed(new KeyEvent(ScanCodes.SCAN_ESCAPE,0,0));
    check(list.getStrings().containsAll(List.of("minecraft:chest","minecraft:diamond_ore","minecraft:deepslate_iron_ore","minecraft:ancient_debris","minecraft:nether_quartz_ore","minecraft:lava","minecraft:water"))&&list.getStrings().size()==22,"ores imported once "+list.getStrings());

    mc.createWorldOpenFlows().createFreshLevel("lighting-test",new LevelSettings("Lighting",GameType.CREATIVE,new LevelSettings.DifficultySettings(Difficulty.PEACEFUL,false,false),true,WorldDataConfiguration.DEFAULT),new WorldOptions(123L,false,false),WorldPresets::createTestWorldDimensions,mc.gui.screen());
   }
   case 7 -> {
    if(mc.level.getGameTime()<60)return;
    sample=mc.player.blockPosition().above(8);
    for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)
     mc.level.setBlock(sample.offset(x,1,z),Blocks.STONE.defaultBlockState(),3,512);
    mc.level.setBlock(sample.below(),Blocks.DIAMOND_ORE.defaultBlockState(),3,512);
    mc.level.setBlock(sample.east(),Blocks.STONE.defaultBlockState(),3,512);
    mc.level.setBlock(sample.east(2).below(),Blocks.STONE.defaultBlockState(),3,512);
    mc.level.setBlock(sample.east(2),Blocks.TORCH.defaultBlockState(),3,512);
    time(mc,"noon");
    Configs.BLOCK_RENDER_LIST_MODE.setOptionListValue(BlockRenderListMode.WHITELIST);
    Configs.CUSTOM_BLOCK_RENDER_DISABLE.setBooleanValue(true);
   }
   case 8 -> {
    check(FilteredLighting.active(),"engine active "+Configs.isConfigLoaded()+" "+Configs.CUSTOM_BLOCK_RENDER_DISABLE.getBooleanValue()+" "+Configs.BLOCK_RENDER_LIST_MODE.getOptionListValue()+" "+list.getStrings().size());
    int light=FilteredLighting.sample(sample,0);
    int sky=LightCoordsUtil.sky(light),block=LightCoordsUtil.block(light);
    int raw=mc.level.getBrightness(LightLayer.SKY,sample);
    check(raw<15 && sky==15,"sky through hidden roof "+sky+" original "+raw);
    check(block==12,"torch through hidden stone "+block);
    if(!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium")){
     var region=new net.minecraft.client.renderer.chunk.RenderRegionCache().createRegion(mc.level,net.minecraft.core.SectionPos.asLong(sample));
     int rendered=new net.minecraft.client.renderer.block.BlockModelLighter.Cache().getLightCoords(Blocks.AIR.defaultBlockState(),region,sample);
     check(rendered==light,"renderer light "+rendered);
    }
    var filter=io.github.halfmasa.xaerobinding.feature.renderfilter.RenderFilterController.INSTANCE;
    Configs.DISABLE_NON_SOURCE_FLUID_RENDERING.setBooleanValue(true);
    Configs.DISABLE_FLUID_RENDERING.setBooleanValue(true);
    for(var fluid: List.of(net.minecraft.world.level.material.Fluids.WATER,net.minecraft.world.level.material.Fluids.LAVA)){
     for(var state:List.of(fluid.getSource(false),fluid.getFlowing(4,false),fluid.getFlowing(8,true))){
      check(!filter.hideBlock(state.createLegacyBlock())&&!filter.hideFluid(state),"visible "+state);
     }
    }
    Configs.DISABLE_NON_SOURCE_FLUID_RENDERING.setBooleanValue(false);
    Configs.DISABLE_FLUID_RENDERING.setBooleanValue(false);
    var face=net.minecraft.client.renderer.block.FluidRenderer.class.getDeclaredMethod("isFaceOccludedByNeighbor",net.minecraft.core.Direction.class,float.class,net.minecraft.world.level.block.state.BlockState.class);
    face.setAccessible(true);
    check(!(boolean)face.invoke(null,net.minecraft.core.Direction.EAST,1f,Blocks.STONE.defaultBlockState()),"exposed liquid next to hidden stone");
    check((boolean)face.invoke(null,net.minecraft.core.Direction.EAST,1f,Blocks.DIAMOND_ORE.defaultBlockState()),"visible ore occludes liquid");
    // SODIUM_CHECK
    check(FilteredLighting.sampleState(mc.level.getBlockState(sample.above())).isAir(),"air AO");
    check(!FilteredLighting.sampleState(mc.level.getBlockState(sample.below())).isAir(),"visible ore");
    check(mc.level.getBlockState(sample.above()).is(Blocks.STONE),"real roof intact");
    day=mc.level.getSkyDarken();time(mc,"midnight");
    mc.level.setBlock(sample.east(2),Blocks.AIR.defaultBlockState(),3,512);
    mc.level.setBlock(sample.above(),Blocks.DIAMOND_ORE.defaultBlockState(),3,512);
   }
   case 9 -> {
    int light=FilteredLighting.sample(sample,0);
    check(LightCoordsUtil.sky(light)<15,"visible ore blocks sky "+LightCoordsUtil.sky(light));
    check(LightCoordsUtil.block(light)==0,"torch removed");
    check(mc.level.getSkyDarken()>day,"night darkens sky "+day+" -> "+mc.level.getSkyDarken());
    Configs.BLOCK_RENDER_KEEP_LIGHT.setBooleanValue(false);
   }
   case 10 -> {
    check(!FilteredLighting.active()&&FilteredLighting.sample(sample,0)==0,"lighting disabled");
    System.out.println("MULTIPLAYER_PASS");instance=null;mc.stop();
   }
  }
  if(mc.level!=null)since=mc.level.getGameTime();
  System.out.println("LIGHT_STAGE "+stage);stage++;frames=0;
 }catch(Throwable t){t.printStackTrace();System.out.println("MULTIPLAYER_FAIL");instance=null;mc.stop();}}
}
"""

if __name__ == '__main__':
    gradle = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle'))
    if gradle.name == '.gradle' and gradle.is_absolute():
        os.environ['USERPROFILE' if os.name == 'nt' else 'HOME'] = str(gradle.parent)
    harness.SOURCE = SOURCE
    harness.compat.classpath = groups.classpath
    sodium = next((Path(value) for value in sys.argv if 'sodium' in Path(value).name and value.endswith('.jar')), None)
    if sodium:
        harness.compat.classpath = lambda version, artifact: groups.classpath(version, artifact) + os.pathsep + str(sodium)
        harness.SOURCE = SOURCE.replace('// SODIUM_CHECK', """
    var section=net.minecraft.core.SectionPos.of(sample);
    var cache=new net.caffeinemc.mods.sodium.client.world.cloned.ClonedChunkSectionCache(mc.level);
    var slice=new net.caffeinemc.mods.sodium.client.world.LevelSlice(mc.level);
    slice.copyData(net.caffeinemc.mods.sodium.client.world.LevelSlice.prepare(mc.level,section,cache));
    var data=new net.caffeinemc.mods.sodium.client.model.light.data.ArrayLightDataCache(slice);
    data.reset(section);
    int rendered=net.caffeinemc.mods.sodium.client.model.light.data.LightDataAccess.getLightmap(data.get(sample.getX(),sample.getY(),sample.getZ()));
    check(rendered==light,"Sodium renderer light "+rendered);
    var renderer=new net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer(new net.caffeinemc.mods.sodium.client.model.light.LightPipelineProvider(data));
    var side=renderer.getClass().getDeclaredMethod("isFullBlockFluidSideVisible",net.minecraft.world.level.BlockGetter.class,BlockPos.class,net.minecraft.core.Direction.class,net.minecraft.world.level.material.FluidState.class);
    side.setAccessible(true);
    check((boolean)side.invoke(renderer,slice,sample,net.minecraft.core.Direction.EAST,Blocks.LAVA.defaultBlockState().getFluidState()),"Sodium lava exposed against hidden stone");
    var exposed=renderer.getClass().getDeclaredMethod("isFluidSideExposed",net.minecraft.client.renderer.block.BlockAndTintGetter.class,net.minecraft.world.level.block.state.BlockState.class,BlockPos.class,net.minecraft.core.Direction.class,float.class);
    exposed.setAccessible(true);
    check((boolean)exposed.invoke(renderer,slice,Blocks.WATER.defaultBlockState(),sample.east(),net.minecraft.core.Direction.EAST,0.5f),"Sodium flowing water exposed");
    slice.reset();
""")
    harness.startup.production_command = groups.launch
    sys.exit(harness.main())
