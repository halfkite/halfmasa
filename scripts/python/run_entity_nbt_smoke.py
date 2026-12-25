"""26.3 production client. Test presets against entities actually synced by an integrated server."""
import os
from pathlib import Path
import sys
import run_picker_groups_smoke as groups
import run_better_multiplayer_smoke as harness

SOURCE = groups.SOURCE.split('public final class')[0] + r"""
import java.util.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import io.github.halfmasa.xaerobinding.feature.*;
import io.github.halfmasa.xaerobinding.config.*;
import io.github.halfmasa.xaerobinding.gui.EntityGlowRulesScreen;
public final class MultiplayerSmoke implements ClientModInitializer {
 static MultiplayerSmoke instance;
 int stage,frames;
 GuiBase s;
 long since;
 String blue="minecraft:axolotl{Variant:4}";
 List<String> presets;
 public void onInitializeClient(){instance=this;}
 public static void frame(Minecraft mc){if(instance!=null)instance.tick(mc);}
 void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);System.out.println("MULTIPLAYER_CHECK "+msg);}
 void click(int x,int y){var e=new MouseButtonEvent(x,y,new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));s.mouseClicked(e,false);s.mouseReleased(e);}
 void shot(Minecraft mc,String name){
  net.minecraft.client.Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{try{image.writeToFile(mc.gameDirectory.toPath().resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}finally{image.close();}});
 }
 void tick(Minecraft mc){try{
  if(mc.gui.overlay()!=null||++frames<12)return;
  if(stage>0&&(mc.player==null||mc.level==null))return;
  switch(stage){
   case 0 -> {
    if(!(mc.gui.screen() instanceof TitleScreen))return;
    check(EntityEntry.parse("zombie{IsBaby:1b}tail")==null&&EntityEntry.parse("zombie{")==null,"malformed rejected");
    check(EntityEntry.parse("Axolotl{Variant:4}").id().toString().equals("minecraft:axolotl"),"namespace");
    var rule=new EntityGlowRule(EntityGlowRule.TargetType.ENTITY,EntityEntry.parse(blue).id(),0xff112233,true,"B",0,"{Tags:[\"A|B\"]}");
    check(rule.equals(EntityGlowRule.parse(rule.encode()))&&rule.withEnabled(false).key().equals(rule.key()),"mixed case and hotkey roundtrip");
    mc.createWorldOpenFlows().createFreshLevel("nbt-test",new LevelSettings("NBT",GameType.CREATIVE,new LevelSettings.DifficultySettings(Difficulty.NORMAL,false,false),true,WorldDataConfiguration.DEFAULT),new WorldOptions(123L,false,false),WorldPresets::createTestWorldDimensions,mc.gui.screen());
   }
   case 1 -> {
    if(mc.level.getGameTime()<60)return;
    var entries=RegistryIndex.search(Set.of(RegistryIndex.Kind.ENTITY),"",e->e.id().contains("{"));
    presets=entries.stream().map(RegistryIndex.Entry::id).toList();
    check(presets.size()==22&&presets.contains(blue),"presets "+presets.size());
    check(RegistryIndex.search(Set.of(RegistryIndex.Kind.ENTITY),"蓝色美西螈",e->true).stream().anyMatch(e->blue.equals(e.id())),"search blue axolotl");
    var server=mc.getSingleplayerServer();
    var p=mc.player.blockPosition();
    server.execute(()->{
     var all=new ArrayList<>(presets);all.add("minecraft:axolotl{Variant:0}");
     int i=0;
     for(String id:all){
      int brace=id.indexOf('{');
      String pos=(p.getX()+2+i%6*2)+" "+p.getY()+" "+(p.getZ()+2+i/6*2);
      server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"summon "+id.substring(0,brace)+" "+pos+" {NoAI:1b,Invulnerable:1b,PersistenceRequired:1b,"+id.substring(brace+1));
      i++;
     }
    });
    since=mc.level.getGameTime();
   }
   case 2 -> {
    if(mc.level.getGameTime()<since+40)return;
    var entities=new ArrayList<Entity>();mc.level.entitiesForRendering().forEach(entities::add);
    int failed=0;
    for(String text:presets){
     var idx=EntityEntry.compile(List.of(text),new HashSet<>());
     long count=entities.stream().filter(idx::contains).count();
     System.out.println("NBT_RESULT "+text+" "+count);
     if(count!=1)failed++;
    }
    check(failed==0,"synced variants failures "+failed);
    var generic=new EntityGlowRule(EntityGlowRule.TargetType.ENTITY,EntityEntry.parse(blue).id(),0xff112233);
    Configs.ENTITY_GLOW_RULES.setStrings(List.of(generic.encode()));
    Configs.BETTER_REGISTRY_PICKER.setBooleanValue(true);
    GuiBase.openGui(new EntityGlowRulesScreen(null,false));s=(GuiBase)mc.gui.screen();
   }
   case 3 -> click(32,39);
   case 4 -> {
    shot(mc,"editor");
    var drafts=s.getClass().getDeclaredField("drafts");drafts.setAccessible(true);
    var draft=((List<?>)drafts.get(s)).get(1);
    var open=s.getClass().getDeclaredMethod("openTargetPicker",draft.getClass());open.setAccessible(true);open.invoke(s,draft);
   }
   case 5 -> {
    s=(GuiBase)mc.gui.screen();check(s instanceof RegistryPickerScreen,"picker open");
    shot(mc,"entity-presets");click(mc.getWindow().getGuiScaledWidth()/2-140,115);
   }
   case 6 -> {
    check(mc.gui.screen() instanceof EntityGlowRulesScreen,"picked");
    shot(mc,"filled");s=(GuiBase)mc.gui.screen();click(265,301);
   }
   case 7 -> {
    var rules=EntityGlowRule.loadRules(false);
    check(rules.size()==2&&rules.get(1).target().equals(blue),"saved blue and generic "+rules);
    Configs.ENTITY_GLOW_MODE.setOptionListValue(EntityGlowMode.SINGLE);
    Configs.ENTITY_GLOW_HIGHLIGHT.setBooleanValue(true);
    Configs.CUSTOM_ENTITY_RENDER_DISABLE.setBooleanValue(true);
    Configs.ENTITY_RENDER_DISABLE_MODE.setOptionListValue(EntityRenderDisableMode.BLACKLIST);
    Configs.ENTITY_RENDER_DISABLE_BLACKLIST.setStrings(List.of(blue));EntityRenderDisableService.reload();
    Configs.ENTITY_AGGREGATION_LIST_MODE.setOptionListValue(EntityAggregationListMode.WHITELIST);
    Configs.ENTITY_AGGREGATION_WHITELIST.setStrings(List.of(blue));EntityRenderAggregation.reloadEntityLists();
    var agg=EntityRenderAggregation.class.getDeclaredMethod("matchesList",Entity.class);agg.setAccessible(true);
    Configs.RANGE_FEEDING_WHITELIST.setStrings(List.of(blue));
    var feeding=RangeFeedingService.getInstance();feeding.reloadLists();
    var field=feeding.getClass().getDeclaredField("whitelist");field.setAccessible(true);
    var white=(EntityEntry.Index<?>)field.get(feeding);
    int tested=0;
    for(var e:mc.level.entitiesForRendering())if(e instanceof net.minecraft.world.entity.animal.axolotl.Axolotl ax){
     boolean rare=ax.getVariant()==net.minecraft.world.entity.animal.axolotl.Axolotl.Variant.BLUE;
     check(EntityGlowService.resolve(ax)==rules.get(rare?1:0).color(),"glow "+rare);
     check(EntityRenderDisableService.shouldHide(ax)==rare&&white.contains(ax)==rare&&(boolean)agg.invoke(null,ax)==rare,"other filters "+rare);
     tested++;
    }
    check(tested==2,"both axolotls");
    var list=Configs.ENTITY_RENDER_DISABLE_BLACKLIST;
    list.setStrings(List.of("minecraft:zombie","minecraft:axolotl"));
    GuiBase.openGui(new GuiStringListEdit(list,new HalfMasaConfigScreen(),null,mc.gui.screen()));
    s=(GuiBase)mc.gui.screen();
   }
   case 8 -> {

    click(205,76);
    s.keyPressed(new KeyEvent(ScanCodes.SCAN_END,0,0));
    for(char c:"{Variant:4}".toCharArray())s.charTyped(new CharacterEvent(c));
   }
   case 9 -> {
    shot(mc,"manual");
    s.keyPressed(new KeyEvent(ScanCodes.SCAN_ESCAPE,0,0));
   }
   case 10 -> {
    var values=Configs.ENTITY_RENDER_DISABLE_BLACKLIST.getStrings();
    check(values.equals(List.of("minecraft:zombie",blue)),"typed inline NBT preserves first row "+values);
    check(Configs.getExpansionChildren(Configs.CUSTOM_ENTITY_RENDER_DISABLE).contains(Configs.ENTITY_RENDER_GROUP_ADD),"add hotkey visible");
    check(Configs.ALL.stream().noneMatch(c->c.getName().equals("entityRenderGroupRemove"))&&Configs.HOTKEYS.contains(Configs.BLOCK_RENDER_GROUP_REMOVE),"only entity remove retired");
    check(mc.gui.screen()==null,"in game");
    Configs.ENTITY_RENDER_GROUP_ADD.setHotkeyStringValue("G");
    fi.dy.masa.malilib.event.InputEventHandler.getKeybindManager().updateUsedKeys();
    var handler=(fi.dy.masa.malilib.event.InputEventHandler)fi.dy.masa.malilib.event.InputEventHandler.getInputManager();
    var event=new KeyEvent(ScanCodes.SCAN_G,0,0);
    for(var mode:List.of(EntityRenderDisableMode.BLACKLIST,EntityRenderDisableMode.WHITELIST)){
     Configs.ENTITY_RENDER_DISABLE_MODE.setOptionListValue(mode);
     var list=mode==EntityRenderDisableMode.BLACKLIST?Configs.ENTITY_RENDER_DISABLE_BLACKLIST:Configs.ENTITY_RENDER_DISABLE_WHITELIST;
     list.setStrings(List.of("axolotl{ Variant: 4 }"));
     for(var e:mc.level.entitiesForRendering())if(e instanceof net.minecraft.world.entity.animal.axolotl.Axolotl){
      mc.hitResult=new net.minecraft.world.phys.EntityHitResult(e);
      for(int i=0;i<2;i++){handler.onKeyInput(event,1,mc);handler.onKeyInput(event,0,mc);}
     }
     check(list.getStrings().equals(List.of("axolotl{ Variant: 4 }","minecraft:axolotl{Variant:0}")),mode+" quick pick "+list.getStrings());
    }
    System.out.println("MULTIPLAYER_PASS");instance=null;mc.stop();
   }
  }
  System.out.println("NBT_STAGE "+stage);stage++;frames=0;
 }catch(Throwable t){t.printStackTrace();System.out.println("MULTIPLAYER_FAIL");instance=null;mc.stop();}}
}
"""

if __name__ == '__main__':
    gradle = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle'))
    if gradle.name == '.gradle' and gradle.is_absolute():
        os.environ['USERPROFILE' if os.name == 'nt' else 'HOME'] = str(gradle.parent)
    harness.SOURCE = SOURCE
    harness.compat.classpath = groups.classpath
    harness.startup.production_command = groups.launch
    sys.exit(harness.main())
