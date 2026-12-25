"""Exercise 26.3 list grouping through the production client. Run with --artifact <jar>."""
import os
from pathlib import Path
import sys

import run_better_multiplayer_smoke as harness


# Reuse the existing isolated client and frame mixin; no multiplayer tests are started.
SOURCE = """package io.github.halfmasa.multiplayersmoke;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.client.input.*;
import fi.dy.masa.malilib.gui.*;
import fi.dy.masa.malilib.util.input.ScanCodes;
import io.github.halfmasa.xaerobinding.gui.HalfMasaConfigScreen;
import io.github.halfmasa.xaerobinding.picker.*;
import io.github.halfmasa.xaerobinding.config.Configs;
import fi.dy.masa.malilib.hotkeys.*;
public final class MultiplayerSmoke implements ClientModInitializer {
 static MultiplayerSmoke instance;
 int stage,frames;
 GuiBase s;
 String stone="minecraft:stone",dirt="minecraft:dirt";
 public void onInitializeClient(){instance=this;}
 public static void frame(Minecraft mc){if(instance!=null)instance.tick(mc);}
 void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);System.out.println("MULTIPLAYER_CHECK "+msg);}
 void click(int x,int y){var e=new MouseButtonEvent(x,y,new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));s.mouseClicked(e,false);s.mouseReleased(e);}
 void type(String t){for(char c:t.toCharArray())s.charTyped(new CharacterEvent(c));}
 void status(boolean on)throws Exception{
  var method=PickerGroupHotkeys.class.getDeclaredMethod("statusMessage",fi.dy.masa.malilib.config.IConfigStringList.class,String.class,boolean.class);
  method.setAccessible(true);
  var owner=Configs.BLOCK_RENDER_BLACKLIST;
  Component text=(Component)method.invoke(null,owner,"立刻让两人",on);
  String word=on?"开启":"关闭";
  check(text.getString().equals(owner.getConfigGuiDisplayName()+" 立刻让两人 分组 "+word),text.getString());
  var tail=text.toFlatList().getLast();
  var expected=net.minecraft.network.chat.Style.EMPTY.withColor(on?ChatFormatting.GREEN:ChatFormatting.RED);
  check(tail.getString().equals(word)&&expected.getColor().equals(tail.getStyle().getColor()),"colored "+word);
 }
 void answer(Minecraft mc,boolean yes)throws Exception{
  var dialog=mc.gui.screen();
  check(dialog instanceof ConfirmScreen,"populated group requests confirmation");
  var field=ConfirmScreen.class.getDeclaredField(yes?"yesButton":"noButton");
  field.setAccessible(true);
  var button=(net.minecraft.client.gui.components.Button)field.get(dialog);
  var event=new MouseButtonEvent(button.getX()+4,button.getY()+4,new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
  dialog.mouseClicked(event,false);
  check(mc.gui.screen()==s,"returned to editor");
 }
 void whitelist(Minecraft mc){
  GuiBase.openGui(new GuiStringListEdit(Configs.BLOCK_RENDER_WHITELIST,new HalfMasaConfigScreen(),null,mc.gui.screen()));
  check(mc.gui.screen() instanceof PickerGroupScreen,"whitelist native dialog");
  s=(GuiBase)mc.gui.screen();
 }
 int scroll(){
  return ((io.github.halfmasa.xaerobinding.mixin.GuiListBaseAccessor)s).halfmasa$getListWidget().getScrollbar().getValue();
 }
 void open(Minecraft mc){
  GuiBase.openGui(new GuiStringListEdit(Configs.BLOCK_RENDER_BLACKLIST,new HalfMasaConfigScreen(),null,mc.gui.screen()));
  check(mc.gui.screen() instanceof PickerGroupScreen,"group screen via native editor "+mc.gui.screen());
  s=(GuiBase)mc.gui.screen();
 }
 void hotkey()throws Exception{
  var key=PickerGroupHotkeys.keys().getFirst().getKeybind();
  check(key.getKeys().contains(ScanCodes.SCAN_G),"G binding "+key.getKeys());
  // The test runs on the title screen. Allow this binding in GUI context only for this check.
  key.setSettings(KeybindSettings.GUI);
  var handler=(fi.dy.masa.malilib.event.InputEventHandler)fi.dy.masa.malilib.event.InputEventHandler.getInputManager();
  var event=new KeyEvent(ScanCodes.SCAN_G,0,0);
  handler.onKeyInput(event,1,Minecraft.getInstance());
  handler.onKeyInput(event,0,Minecraft.getInstance());
 }
 void tick(Minecraft mc){try{
 if(mc.gui.overlay()!=null||++frames<10)return;
 var owner=Configs.BLOCK_RENDER_BLACKLIST;
 switch(stage){
 case 0 -> {
  if(frames<20||!(mc.gui.screen() instanceof TitleScreen))return;
  check(Configs.REGISTRY_PICKER_GROUPS.getBooleanValue(),"default enabled");
  check(io.github.halfmasa.xaerobinding.gui.HalfMasaConfigExpansionProvider.getBuiltInGroupTemplates().toString().contains("registryPickerGroups"),"config child");
  owner.setStrings(List.of(stone,dirt,stone));
  open(mc);
 }
 case 1 -> {click(455,55);}
 case 2 -> {type("Mine");click(468,123);}
 case 3 -> click(190,79);
 case 4 -> click(468,145);
 case 5 -> click(190,79);
 case 6 -> click(488,123);
 case 7 -> {click(400,79);s.keyPressed(new KeyEvent(ScanCodes.SCAN_G,0,0));s.keyPressed(new KeyEvent(ScanCodes.SCAN_ESCAPE,0,0));}
 case 8 -> {net.minecraft.client.Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{try{image.writeToFile(mc.gameDirectory.toPath().resolve("groups.png"));}catch(Exception e){throw new RuntimeException(e);}finally{image.close();}});}
 case 9 -> click(500,55);
 case 10 -> {
  check(owner.getStrings().equals(List.of(stone,stone)),"entry state with duplicates "+owner.getStrings());
  check(PickerGroupHotkeys.keys().size()==1,"binding persisted "+PickerGroupHotkeys.keys());
  hotkey();}
 case 11 -> {check(owner.getStrings().equals(List.of(stone)),"group off "+owner.getStrings());
  PickerGroupHotkeys.reload();hotkey();}
 case 12 -> {check(owner.getStrings().equals(List.of(stone,stone)),"group restored "+owner.getStrings());
  Configs.REGISTRY_PICKER_GROUPS.setBooleanValue(false);
  GuiBase.openGui(new GuiStringListEdit(owner,new HalfMasaConfigScreen(),null,mc.gui.screen()));
  check(mc.gui.screen().getClass()==GuiStringListEdit.class,"fallback editor");
  GuiBase.openGui(((GuiStringListEdit)mc.gui.screen()).getParent());
  Configs.REGISTRY_PICKER_GROUPS.setBooleanValue(true);
  open(mc);
 }
 case 13 -> {click(488,123);}
 case 14 -> {click(500,55);}
 case 15 -> {
  check(owner.getStrings().equals(List.of(stone,dirt,stone)),"restored disabled row "+owner.getStrings());
  Configs.BLOCK_RENDER_WHITELIST.setStrings(List.of());
  whitelist(mc);
 }
 case 16 -> click(175,79);
 case 17 -> {click(210,79);type(stone);}
 case 18 -> s.keyPressed(new KeyEvent(ScanCodes.SCAN_ESCAPE,0,0));
 case 19 -> {
  check(Configs.BLOCK_RENDER_WHITELIST.getStrings().equals(List.of(stone)),"empty list add and Escape save");
  Configs.BLOCK_RENDER_WHITELIST.setStrings(java.util.Collections.nCopies(32,dirt));
  whitelist(mc);
 }
 case 20 -> s.mouseScrolled(220,100,0,-1);
 case 21 -> {
  check(scroll()>0,"native scroll "+scroll());
  previous=scroll();
  click(210,79);type("x");click(509,79);
 }
 case 22 -> {
  check(mc.gui.screen() instanceof RegistryPickerScreen,"entry picker opened");
  mc.gui.screen().keyPressed(new KeyEvent(ScanCodes.SCAN_ESCAPE,0,0));
 }
 case 23 -> {
  check(mc.gui.screen()==s && scroll()==previous,"picker return preserves scroll");
  click(500,55);
 }
 case 24 -> {
  var rows=Configs.BLOCK_RENDER_WHITELIST.getStrings();
  check(rows.size()==32 && rows.get(previous).contains("x") && rows.getFirst().equals(dirt),"scrolled edit preserved");
  status(true);status(false);
  open(mc);
 }
 case 25 -> {click(488,123);click(461,79);}
 case 26 -> {
  net.minecraft.client.Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{try{image.writeToFile(mc.gameDirectory.toPath().resolve("confirm.png"));}catch(Exception e){throw new RuntimeException(e);}finally{image.close();}});
  answer(mc,false);
 }
 case 27 -> click(461,79);
 case 28 -> answer(mc,true);
 case 29 -> click(455,55);
 case 30 -> click(461,79);
 case 31 -> {check(mc.gui.screen()==s,"empty group dissolves immediately");click(500,55);}
 case 32 -> {
  check(PickerGroupHotkeys.keys().isEmpty(),"dissolved binding removed");
  check(owner.getStrings().equals(List.of(stone,stone)),"dissolve preserves active rows");
  open(mc);
 }
 case 33 -> {click(488,123);click(500,55);}
 case 34 -> {
  check(owner.getStrings().equals(List.of(stone,stone,dirt)),"disabled row retained in ungrouped");
  System.out.println("MULTIPLAYER_PASS");instance=null;mc.stop();
 }
 }
 stage++;frames=0;
 }catch(Throwable t){t.printStackTrace();System.out.println("MULTIPLAYER_FAIL");instance=null;mc.stop();}}
 int previous;
}
"""


def classpath(version, artifact):
    if version != '26.3':
        raise ValueError('The group editor fixture targets 26.3')
    cache = Path.home() / '.gradle/caches'
    paths = [artifact, cache / 'fabric-loom/26.3/minecraft-client.jar']
    for module in ('maven.modrinth/GcWjdA9I/DPcJACN6', 'net.fabricmc/fabric-loader/0.19.5',
                   'net.fabricmc/sponge-mixin/*', 'com.mojang/brigadier/*', 'org.jspecify/jspecify/*', 'it.unimi.dsi/fastutil/*',
                   'com.google.guava/guava/*', 'com.mojang/datafixerupper/*', 'com.google.code.gson/gson/*'):
        paths.extend(sorted((cache / 'modules-2/files-2.1').glob(module + '/*/*.jar')))
    return os.pathsep.join(str(p) for p in paths if not p.name.endswith(('-sources.jar', '-javadoc.jar')))


production_command = harness.startup.production_command


def launch(args, game, mod):
    command = production_command(args, game, mod)
    options = game / 'options.txt'
    options.write_text(options.read_text(encoding='utf-8').replace('en_us', 'zh_cn'), encoding='utf-8')
    command[command.index('--width') + 1] = '672'
    command[command.index('--height') + 1] = '320'
    return command


if __name__ == '__main__':
    # The shared launcher resolves dependencies relative to the default Gradle home.
    gradle = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle'))
    if gradle.name == '.gradle' and gradle.is_absolute():
        os.environ['USERPROFILE' if os.name == 'nt' else 'HOME'] = str(gradle.parent)
    harness.SOURCE = SOURCE
    harness.compat.classpath = classpath
    harness.startup.production_command = launch
    sys.exit(harness.main())
