"""Run with --version <target> --artifact <HalfMasa jar> --extra-mod <matching Xaero Minimap jar>.

For ports, generate the target's portTestClasspath before launching the fixture.
"""
import os
from pathlib import Path
import sys

import run_picker_groups_smoke as groups
import run_better_multiplayer_smoke as harness


PATH_MIXIN = r"""package io.github.halfmasa.multiplayersmoke.mixin;
import io.github.halfmasa.multiplayersmoke.MultiplayerSmoke;
import io.github.halfmasa.xaerobinding.binding.WorldBindingStore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=WorldBindingStore.class,remap=false)
public class BindingPathMixin {
 @Inject(method="getSingleplayerWorldRoot",at=@At("HEAD"),cancellable=true)
 private static void testRoot(CallbackInfoReturnable<java.nio.file.Path> ci) {
  if(MultiplayerSmoke.override)ci.setReturnValue(MultiplayerSmoke.root);
 }
}
"""

SOURCE = r"""package io.github.halfmasa.multiplayersmoke;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import java.util.*;
import java.nio.file.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import io.github.halfmasa.xaerobinding.feature.*;
import io.github.halfmasa.xaerobinding.feature.renderfilter.*;
import io.github.halfmasa.xaerobinding.config.*;
import io.github.halfmasa.xaerobinding.binding.WorldBindingStore;
import io.github.halfmasa.xaerobinding.waypoint.WaypointBundleService;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.world.container.MinimapWorldContainer;
import xaero.common.minimap.waypoints.Waypoint;

public final class MultiplayerSmoke implements ClientModInitializer {
 public static boolean override;
 public static Path root;
 static MultiplayerSmoke instance;
 int stage, failures;
 long since;
 public void onInitializeClient(){instance=this;}
 public static void frame(Minecraft mc){if(instance!=null)instance.tick(mc);}
 void check(boolean ok,String msg){
  if(!ok) failures++;
  System.out.println("MULTIPLAYER_CHECK "+(ok?"PASS ":"FAIL ")+msg);
 }
 void bindings(Path dir)throws Exception{
  boolean enabled=Configs.ENABLE_WORLD_BINDING.getBooleanValue();
  override=true;
  try{
   root=dir.resolve("review-A");
   Configs.ENABLE_WORLD_BINDING.setBooleanValue(true);
   WorldBindingStore.resolveMinimapRoot("A");
   WorldBindingStore.ensureCurrentWorldBinding();
   root=null;
   WorldBindingStore.ensureCurrentWorldBinding();
   root=dir.resolve("review-B");
   WorldBindingStore.ensureCurrentWorldBinding();
   check(!Files.exists(root.resolve("config/halfmasa/"+WorldBindingStore.FILE_NAME)), "no inherited binding before Xaero callback");
   check("B".equals(WorldBindingStore.resolveWorldMapRoot("B")), "B has independent map");
   root=null;
   WorldBindingStore.ensureCurrentWorldBinding();
   root=dir.resolve("review-A");
   Path path=root.resolve("config/halfmasa/"+WorldBindingStore.FILE_NAME);
   Files.writeString(path,Files.readString(path).replace("\"A\"","\"Restored\""));
   check("Restored".equals(WorldBindingStore.resolveMinimapRoot("A")),"reopen reads restored binding");
   root=dir.resolve("review-C");
   Configs.ENABLE_WORLD_BINDING.setBooleanValue(false);
   WorldBindingStore.resolveMinimapRoot("C");
   Configs.ENABLE_WORLD_BINDING.setBooleanValue(true);
   WorldBindingStore.ensureCurrentWorldBinding();
   check("C".equals(WorldBindingStore.resolveWorldMapRoot("changed")), "enable within same session");
  }finally{
   override=false;
   Configs.ENABLE_WORLD_BINDING.setBooleanValue(enabled);
   WorldBindingStore.ensureCurrentWorldBinding();
  }
 }
 void fluids()throws Exception{
  var controller=RenderFilterController.INSTANCE;
  var field=controller.getClass().getDeclaredField("effectiveBlocks");field.setAccessible(true);
  var saved=field.get(controller);
  var water=Blocks.WATER.defaultBlockState().getFluidState();
  var lava=Blocks.LAVA.defaultBlockState().getFluidState();
  Configs.DISABLE_FLUID_RENDERING.setBooleanValue(false);
  Configs.DISABLE_NON_SOURCE_FLUID_RENDERING.setBooleanValue(false);
  try{
   field.set(controller,new RenderFilterRules.Snapshot<>(true,Set.of(Blocks.WATER)));
   check(!controller.hideFluid(water)&&controller.hideFluid(lava),"water whitelist excludes lava");
   Configs.DISABLE_FLUID_RENDERING.setBooleanValue(true);
   check(!controller.hideFluid(water),"explicit water overrides global disable");
   Configs.DISABLE_FLUID_RENDERING.setBooleanValue(false);
   field.set(controller,new RenderFilterRules.Snapshot<>(true,Set.of()));
   check(controller.hideFluid(water)&&controller.hideFluid(lava),"hide all includes fluids");
   field.set(controller,new RenderFilterRules.Snapshot<>(false,Set.of(Blocks.LAVA)));
   check(!controller.hideFluid(water)&&controller.hideFluid(lava),"lava blacklist");
   var flowing=Blocks.WATER.defaultBlockState()
       .setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL,4).getFluidState();
   if(flowing.isEmpty()||flowing.isSource())throw new AssertionError("expected flowing water");
   Configs.DISABLE_NON_SOURCE_FLUID_RENDERING.setBooleanValue(true);
   check(!controller.hideFluid(water)&&controller.hideFluid(flowing),"unlisted blacklist respects non-source switch");
   field.set(controller,new RenderFilterRules.Snapshot<>(true,Set.of(Blocks.WATER)));
   check(!controller.hideFluid(flowing),"whitelisted flowing water overrides non-source switch");
   Configs.DISABLE_NON_SOURCE_FLUID_RENDERING.setBooleanValue(false);
  }finally{field.set(controller,saved);}
 }
 void waypoints()throws Exception{
  var current=BuiltInHudModules.MINIMAP.getCurrentSession().getWorldManager().getCurrentWorld();
  var parent=current.getContainer().getRoot();
  var child=parent.addSubContainer(parent.getPath().resolve("review"));
  var a=child.addWorld("reviewA");a.setDimId(Level.OVERWORLD);a.addWaypointSet("Review");
  var b=child.addWorld("reviewB");b.setDimId(Level.OVERWORLD);b.addWaypointSet("Review");
  var left=a.getWaypointSet("Review");var right=b.getWaypointSet("Review");
  left.add(new Waypoint(1,64,0,"A","A",0));right.add(new Waypoint(2,64,0,"B","B",0));
  var names=MinimapWorldContainer.class.getDeclaredField("worldNames");names.setAccessible(true);
  var map=(Map<?,?>)names.get(parent);
  var bundle=WaypointBundleService.export(WaypointBundleService.ExportScope.ALL_DIMENSIONS);
  check(!map.containsKey("review"),"export does not create phantom container names");
  parent.removeName("review");
  left.clear();right.clear();
  var type=WaypointBundleService.class;
  var capture=type.getDeclaredMethod("captureSnapshot");capture.setAccessible(true);
  var snapshot=capture.getReturnType();
  var same=type.getDeclaredMethod("sameState",snapshot,snapshot);same.setAccessible(true);
  var restore=type.getDeclaredMethod("restoreSnapshot",snapshot);restore.setAccessible(true);
  var before=capture.invoke(null);
  WaypointBundleService.importIntoCurrentWorld(bundle.text());
  check(left.size()==1&&right.size()==1&&left.get(0).getName().equals("A")&&right.get(0).getName().equals("B"),"two overworld nodes stay distinct");
  var after=capture.invoke(null);
  check((boolean)same.invoke(null,after,capture.invoke(null)),"unchanged snapshot matches");
  for(var world:parent.getAllWorldsIterable()){
   var set=world.getWaypointSet("Review");
   if(set!=null&&set.size()>0){set.get(0).setName("manual edit");break;}
  }
  check(!(boolean)same.invoke(null,after,capture.invoke(null)),"manual waypoint edit invalidates undo");
  restore.invoke(null,before);
  check(!map.containsKey("review"),"undo leaves parent names unchanged");
  check((boolean)same.invoke(null,before,capture.invoke(null)),"restore original sets");
  child.removeWorld("reviewB");child.removeName("reviewB");
  var original=child.addWorld("waypoints");original.setDimId(Level.OVERWORLD);
  original.addWaypointSet("Original");
  original.getWaypointSet("Original").add(new Waypoint(3,64,0,"Original","O",0));
  var io=BuiltInHudModules.MINIMAP.getCurrentSession().getWorldManagerIO();
  io.saveWorld(original);
  var file=io.getWorldFile(original);
  var contents=Files.readAllBytes(file);
  var saved=capture.invoke(null);
  WaypointBundleService.importIntoCurrentWorld(bundle.text());
  check("waypoints".equals(original.getNode())&&Files.exists(file)&&Arrays.equals(contents,Files.readAllBytes(file))
        &&original.getWaypointSet("Review")==null,"import keeps default world and file intact");
  var sibling=child.getWorldsCopy().stream().filter(w->w.getNode().equals("reviewB")).findFirst().orElse(null);
  check(sibling!=null&&sibling!=original&&sibling.getWaypointSet("Review").size()==1,"import creates missing sibling");
  var imported=capture.invoke(null);
  var history=Class.forName("io.github.halfmasa.xaerobinding.waypoint.WaypointOperationHistory");
  var constructor=history.getDeclaredConstructor();constructor.setAccessible(true);
  var h=constructor.newInstance();
  var record=history.getDeclaredMethod("record",String.class,snapshot,snapshot);record.setAccessible(true);
  var undo=history.getDeclaredMethod("undo");undo.setAccessible(true);
  var redo=history.getDeclaredMethod("redo");redo.setAccessible(true);
  record.invoke(h,"review",saved,imported);
  undo.invoke(h);
  check((boolean)same.invoke(null,saved,capture.invoke(null))&&!((Map<?,?>)names.get(child)).containsKey("reviewB"),
        "undo removes imported world and name");
  redo.invoke(h);
  check((boolean)same.invoke(null,imported,capture.invoke(null)),"redo restores imported world and name");
  if(sibling!=null){
   sibling.getWaypointSet("Review").get(0).setName("edited");
   boolean rejected=false;
   try{undo.invoke(h);}catch(java.lang.reflect.InvocationTargetException e){
    rejected="halfmasa.error.waypoint_history_diverged".equals(e.getCause().getMessage());
   }
   check(rejected&&sibling.getWaypointSet("Review").get(0).getName().equals("edited"),"undo protects user edits");
  }
  if(Arrays.stream(MinimapWorldContainer.class.getMethods()).noneMatch(m->m.getName().equals("getEquivalentDimKey"))){
   // Xaero 25.3.5 derives missing dimension IDs from a directory named dim%...
   var encode=type.getDeclaredMethod("encode",String.class,Object.class);encode.setAccessible(true);
   var helper=BuiltInHudModules.MINIMAP.getCurrentSession().getDimensionHelper();
   for(var directory:List.of(helper.getDimensionDirectoryName(Level.NETHER),"x")){
    var dim=Map.of("node","legacy","containerNodes",List.of(directory),"sets",List.of());
    var encoded=(String)encode.invoke(null,WaypointBundleService.PREFIX,Map.of("format",2,"dimensions",List.of(dim)));
    WaypointBundleService.importIntoCurrentWorld(encoded);
    var target=parent.addSubContainer(parent.getPath().resolve(directory));
    var added=target.getWorldsCopy().stream().filter(w->w.getNode().equals("legacy")).findFirst().orElseThrow();
    check(Objects.equals(added.getDimId(),directory.equals("x")?null:Level.NETHER),"legacy dimension inference "+directory);
   }
  }
 }
 void lists()throws Exception{
  var config=new Configs();
  var feeding=RangeFeedingService.getInstance();
  for(var option:List.of(Configs.ENTITY_AGGREGATION_WHITELIST,Configs.RANGE_FEEDING_WHITELIST))
   option.setStrings(List.of("minecraft:sheep"));
  config.save();
  for(var option:List.of(Configs.ENTITY_AGGREGATION_WHITELIST,Configs.RANGE_FEEDING_WHITELIST)){
   option.setStrings(List.of());
   option.setValueChangeCallback(c->{}); // simulate MaLiLib versions with silent deserialization
  }
  EntityRenderAggregation.reloadEntityLists();feeding.reloadLists();
  config.load();
  var agg=EntityRenderAggregation.class.getDeclaredField("allowedTypes");agg.setAccessible(true);
  var feed=feeding.getClass().getDeclaredField("whitelist");feed.setAccessible(true);
  check(Configs.ENTITY_AGGREGATION_WHITELIST.getStrings().contains("minecraft:sheep")&&
        !((EntityEntry.Index<?>)agg.get(null)).isEmpty(),"aggregation index rebuilt after silent load");
  check(Configs.RANGE_FEEDING_WHITELIST.getStrings().contains("minecraft:sheep")&&
        !((EntityEntry.Index<?>)feed.get(feeding)).isEmpty(),"feeding index rebuilt after silent load");
 }
 void tick(Minecraft mc){try{
  if(mc.gui.overlay()!=null)return;
  if(stage>0&&(mc.player==null||mc.level==null))return;
  switch(stage){
   case 0 -> {
    var screen=mc.gui.screen();
    if(screen==null)return;
    // Xaero can replace the title screen with an optional update notice.
    if(!(screen instanceof TitleScreen)&&!screen.getClass().getSimpleName().equals("GuiUpdateAll"))return;
    System.out.println("REVIEW_START "+screen.getClass().getName());
    mc.createWorldOpenFlows().createFreshLevel("review",new LevelSettings("Review",GameType.CREATIVE,new LevelSettings.DifficultySettings(Difficulty.NORMAL,false,false),true,WorldDataConfiguration.DEFAULT),new WorldOptions(123L,false,false),WorldPresets::createTestWorldDimensions,mc.gui.screen());
   }
   case 1 -> {
    if(mc.level.getGameTime()<60||BuiltInHudModules.MINIMAP.getCurrentSession()==null||
       BuiltInHudModules.MINIMAP.getCurrentSession().getWorldManager().getCurrentWorld()==null)return;
    bindings(mc.gameDirectory.toPath());
    fluids();
    waypoints();
    Configs.ENTITY_RENDER_AGGREGATION.setBooleanValue(true);
    Configs.ENTITY_AGGREGATION_LIST_MODE.setOptionListValue(EntityAggregationListMode.NONE);
    Configs.ENTITY_AGGREGATION_COUNT_ONLY.setBooleanValue(false);
    Configs.ENTITY_AGGREGATION_THRESHOLD.setIntegerValue(2);
    Configs.ENTITY_AGGREGATION_SCAN_INTERVAL.setIntegerValue(2);
    Configs.ENTITY_AGGREGATION_RADIUS.setDoubleValue(5);
    Configs.CUSTOM_ENTITY_RENDER_DISABLE.setBooleanValue(false);
    var server=mc.getSingleplayerServer();var p=mc.player.blockPosition();
    server.execute(()->{
     for(int i=0;i<2;i++){
      String pos=(p.getX()+2+i)+" "+p.getY()+" "+p.getZ();
      server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"summon minecraft:sheep "+pos+" {Color:"+(i==0?6:0)+"b,NoAI:1b,Invulnerable:1b,PersistenceRequired:1b}");
     }
    });
    since=mc.level.getGameTime();
   }
   case 2,3 -> {
    if(mc.level.getGameTime()<since+35)return;
    var sheep=new ArrayList<Entity>();
    var sheepType=EntityEntry.compile(List.of("minecraft:sheep"),new HashSet<>());
    for(var e:mc.level.entitiesForRendering())if(sheepType.contains(e))sheep.add(e);
    var visible=new ArrayList<Entity>();
    EntityRenderAggregation.getInstance().filterForRendering(sheep).forEach(visible::add);
    var pink=EntityEntry.compile(List.of("minecraft:sheep{Color:6b}"),new HashSet<>());
    if(stage==2){
     check(sheep.size()==2&&visible.size()==1&&pink.contains(visible.get(0)),"nearest pink sheep represents group");
     Configs.ENTITY_RENDER_DISABLE_MODE.setOptionListValue(EntityRenderDisableMode.BLACKLIST);
     Configs.ENTITY_RENDER_DISABLE_BLACKLIST.setStrings(List.of("minecraft:sheep{Color:6b}"));
     Configs.CUSTOM_ENTITY_RENDER_DISABLE.setBooleanValue(true);EntityRenderDisableService.reload();
     since=mc.level.getGameTime();
    }else{
     check(visible.size()==1&&!pink.contains(visible.get(0)),"white sheep still visible after hiding representative");
     lists();
     System.out.println(failures==0?"MULTIPLAYER_PASS":"MULTIPLAYER_FAIL "+failures);
     instance=null;mc.stop();
    }
   }
  }
  stage++;
 }catch(Throwable t){t.printStackTrace();System.out.println("MULTIPLAYER_FAIL stage="+stage);instance=null;mc.stop();}}
}
"""

if __name__ == "__main__":
    gradle = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))
    if gradle.name == ".gradle" and gradle.is_absolute():
        os.environ["USERPROFILE" if os.name == "nt" else "HOME"] = str(gradle.parent)
    minimap = Path(sys.argv[sys.argv.index("--extra-mod") + 1]).resolve()
    harness.SOURCE = SOURCE
    harness.EXTRA_SOURCES = [("BindingPathMixin", PATH_MIXIN)]
    port_classpath = harness.compat.classpath
    def review_classpath(version, artifact):
        if version == "26.3":
            return groups.classpath(version, artifact) + os.pathsep + str(minimap)
        # Older targets need Loom's named Xaero classes for compilation and
        # the original intermediary jar only inside the production client.
        return port_classpath(version, artifact)

    harness.compat.classpath = review_classpath
    harness.startup.production_command = groups.launch
    sys.exit(harness.main())
