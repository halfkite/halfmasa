package io.github.halfmasa.voxysmoke;

import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionOverlay;
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionService;
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import me.cortex.voxy.common.voxelization.WorldVoxilizedSectionMipper;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldSection;
import me.cortex.voxy.common.world.WorldUpdater;
import me.cortex.voxy.common.world.other.Mapper;
import me.cortex.voxy.commonImpl.WorldIdentifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

import java.util.Map;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.client.gui.components.LerpingBossEvent;
import static io.github.halfmasa.xaerobinding.config.Configs.VOXY_PREDICT_BAR;
import static io.github.halfmasa.xaerobinding.config.Configs.VOXY_PREDICT_TREES;
import java.util.Arrays;
import java.util.List;

import static io.github.halfmasa.voxysmoke.VoxySmoke.check;
import static io.github.halfmasa.xaerobinding.config.Configs.VOXY_PREDICTION;

/** Runs only in a disposable client. No production code depends on these probes. */
public final class VoxyPredictionProbe {
    static final int X=768, Z=-768;
    static int phase=-2, tick;
    static String stale;
    static long id;
    public static volatile boolean mesh;

    static Component latest(Minecraft mc) throws ReflectiveOperationException {
        var chat=mc.gui.hud.getChat();
        var field=chat.getClass().getDeclaredField("allMessages");
        field.setAccessible(true);
        for(Object raw : (List<?>)field.get(chat)) {
            var message=((GuiMessage)raw).content();
            if (message.getString().startsWith("[HalfMasa]")) return message;
        }
        throw new AssertionError("Missing prediction message");
    }

    static String action(Minecraft mc,String label) throws ReflectiveOperationException {
        var chat=latest(mc);
        for (Component part:chat.getSiblings()) {
            if (part.getStyle().getClickEvent() instanceof ClickEvent.RunCommand run
                    && part.getString().strip().equals("["+label+"]")) {
                check(part.getStyle().getHoverEvent()!=null,"button tooltip");
                check(run.command().startsWith("/voxy predict @"),"opaque panel control");
                return run.command().substring(1);
            }
        }
        throw new AssertionError("No button "+label+" in "+chat.getString());
    }

    static void click(Minecraft mc,String label) throws ReflectiveOperationException {
        mc.getConnection().sendUnattendedCommand(action(mc,label),mc.gui.screen());
    }

    static void bar(Minecraft mc, BossBarColor color, String title) throws ReflectiveOperationException {
        var overlay=mc.gui.hud.getBossOverlay();
        var field=overlay.getClass().getDeclaredField("events");
        field.setAccessible(true);
        int found=0;
        for(Object raw:((Map<?,?>)field.get(overlay)).values()) {
            var event=(LerpingBossEvent)raw;
            String text=event.getName().getString();
            if(!text.startsWith("Voxy "))continue;
            found++;
            check(event.getColor()==color && text.contains(title) && text.contains("%"),"bar: "+text);
        }
        check(found==(color==null?0:1),"prediction bar count "+found+" for "+title);
    }

    static void trees(WorldEngine engine,boolean expected) {
        int logs=0,leaves=0;
        for(int y=1;y<=3;y++) {
            var section=engine.acquire(0,X>>5,y,Z>>5);
            try {
                long[] display=PredictionOverlay.render(engine,section);
                var entries=engine.getMapper().getStateEntries();
                for(long value:display) {
                    if(Mapper.isAir(value))continue;
                    var block=entries[Mapper.getBlockId(value)].state.getBlock();
                    if(block==Blocks.BIRCH_LOG)logs++;
                    if(block==Blocks.BIRCH_LEAVES)leaves++;
                }
                check(Arrays.stream(section._unsafeGetRawDataArray()).allMatch(Mapper::isAir),"trees leaked into cache");
            } finally { section.release(); }
        }
        check(expected ? logs>0 && leaves>0 : logs==0 && leaves==0,"trees="+expected+" logs="+logs+" leaves="+leaves);
        System.out.println("VOXY_SMOKE trees="+expected+" logs="+logs+" leaves="+leaves);
    }

    static void verify(WorldEngine engine) {
        for(int level=0;level<=4;level++) {
            boolean visible=false;
            for(int y=0;y<=3>>level;y++) {
                long key=WorldEngine.getWorldSectionId(level,X>>(5+level),y,Z>>(5+level));
                WorldSection section=engine.acquire(key);
                try {
                    long[] raw=section._unsafeGetRawDataArray();
                    check(Arrays.stream(raw).allMatch(Mapper::isAir),"prediction leaked into L"+level);
                    if(!PredictionOverlay.requested(engine,key))continue;
                    long[] display=PredictionOverlay.render(engine,section);
                    if(Arrays.stream(display).anyMatch(v -> !Mapper.isAir(v))) {
                        check(display!=raw && PredictionOverlay.children(engine,section)!=0,"virtual child mask");
                        visible=true;
                    }
                    check(Arrays.stream(raw).allMatch(Mapper::isAir),"mutated real section");
                } finally { section.release(); }
            }
            check(visible,"missing seed overlay L"+level);
        }
    }

    static void capture(Minecraft mc,WorldEngine engine) {
        var real=VoxelizedSection.createEmpty();
        real.setPosition(X>>4,3,Z>>4);
        long marker=engine.getMapper().getBaseId((byte)15,Blocks.DIAMOND_BLOCK.defaultBlockState(),
                mc.level.getBiome(mc.player.blockPosition()));
        real.section[0]=marker;
        real.lvl0NonAirCount=1;
        WorldVoxilizedSectionMipper.mipSection(real,engine.getMapper());
        WorldUpdater.insertUpdate(engine,real);
        var checkSection=engine.acquire(0,X>>5,1,Z>>5);
        try {
            var out=PredictionOverlay.render(engine,checkSection);
            for(int y=0;y<32;y++) {
                long v=out[WorldSection.getIndex(0,y,0)];
                check(y==16 ? v==marker : Mapper.isAir(v),"real terrain lost at "+y);
            }
            check(!Mapper.isAir(out[WorldSection.getIndex(22,0,0)]),"neighbour lost");
        } finally {checkSection.release();}
    }

    public static boolean step(Minecraft mc,boolean rejoined) throws ReflectiveOperationException {
        var engine=WorldIdentifier.ofEngineNullable(mc.level);
        check(engine!=null,"world engine");
        check(VOXY_PREDICTION.getBooleanValue()==(rejoined || phase!=5),"prediction switch phase "+phase);
        int time=mc.player.tickCount;
        if(rejoined) {
            check(PredictionService.status()==null,"old task after session");
            bar(mc,null,"rejoin");
            verify(engine);
            trees(engine,true);
            capture(mc,engine);
            System.out.println("VOXY_SMOKE PREDICTION PASS rejoin L0-L4 real takeover");
            return true;
        }
        var s=PredictionService.status();
        if (s!=null && s.state().equals("failed")) throw new AssertionError(s.error());
        switch(phase) {
            case -2 -> {
                mc.getConnection().sendCommand("voxy predict auto nether rectangle 8192 4096 here");
                click(mc,"Manual");
                var screen=mc.gui.screen();
                check(screen!=null && screen.getClass().getSimpleName().equals("PredictionInputScreen"),"manual screen");
                var field=(net.minecraft.client.gui.components.EditBox)screen.getFocused();
                var submit=screen.getClass().getDeclaredMethod("submit");
                submit.setAccessible(true);
                field.setValue("9223372036854775808");
                submit.invoke(screen);
                check(mc.gui.screen()==screen,"overflow accepted");
                field.setValue("One local seed");
                submit.invoke(screen);
                check(!latest(mc).getString().contains("One local seed"),"manual seed leaked to chat");
                click(mc,"Start");
                var request=PredictionService.status().request();
                check(request.seed()=="One local seed".hashCode() && request.x()==(int)Math.floor(mc.player.getX()/8)
                        && request.z()==(int)Math.floor(mc.player.getZ()/8),"Nether conversion");
                bar(mc,BossBarColor.GREEN,"Nether");
                VOXY_PREDICT_BAR.setBooleanValue(false);
                tick=time;
                phase++;
            }
            case -1 -> {
                String msg=latest(mc).getString();
                if(!msg.contains("Predicting") && time-tick<200)return false;
                check(msg.contains("Predicting") && msg.contains("Nether") && msg.contains("Rect")
                        && msg.contains("8192") && msg.contains("4096") && msg.contains("Center") && msg.contains("%"),
                        "periodic progress: "+msg);
                bar(mc,null,"hidden");
                VOXY_PREDICT_BAR.setBooleanValue(true);
                click(mc,"Stop");
                System.out.println("VOXY_SMOKE manual entry, overflow, dimension conversion, timed progress passed");
                phase++;
            }
            case 0 -> {
                mc.getConnection().sendCommand("voxy predict help");
                action(mc,"Panel");
                mc.getConnection().sendCommand("voxy predict auto overworld ellipse 8c 6c "+X+" "+Z);
                click(mc,"Start");
                var started=PredictionService.status();
                check(started!=null && started.request().rx()==128 && started.request().rz()==96
                        && started.request().x()==X && started.request().z()==Z && started.request().seed()==123L,"parsed draft");
                stale=action(mc,"Pause");
                click(mc,"Pause");
                check(PredictionService.status().state().equals("paused"),"pause");
                tick=time;
                phase++;
            }
            case 1 -> {
                if(time-tick<10)return false;
                bar(mc,BossBarColor.YELLOW,"paused");
                click(mc,"Resume");
                bar(mc,BossBarColor.GREEN,"Overworld");
                check(PredictionService.status().state().equals("running"),"resume");
                click(mc,"Stop");
                check(PredictionService.status().state().equals("stopped"),"stop");
                bar(mc,null,"stopped");
                id=s.id();
                tick=time;
                phase++;
            }
            case 2 -> {
                if(time-tick<15)return false;
                mc.getConnection().sendCommand("voxy predict 123 overworld circle 160 "+X+" "+Z);
                click(mc,"Start");
                mc.getConnection().sendCommand(stale);
                check(PredictionService.status().state().equals("running") && PredictionService.status().id()!=id,"stale token");
                System.out.println("VOXY_SMOKE prediction help, pause, resume, stop, restart and stale buttons passed");
                phase++;
            }
            case 3 -> {
                if(!s.state().equals("finished"))return false;
                check(s.done()==s.total() && s.total()>0,"progress");
                bar(mc,BossBarColor.GREEN,"100.0%");
                trees(engine,true);
                verify(engine);
                tick=time;
                phase++;
            }
            case 4 -> {
                if(time-tick<55 || (!mesh && time-tick<180))return false;
                bar(mc,null,"finished");
                check(mesh,"Voxy failed to build geometry for the empty predicted region");
                System.out.println("VOXY_SMOKE Voxy built prediction mesh");
                VOXY_PREDICTION.setBooleanValue(false);
                tick=time;
                phase++;
            }
            case 5 -> {
                if(time-tick<5)return false;
                check(!PredictionOverlay.requested(engine,WorldEngine.getWorldSectionId(0,X>>5,1,Z>>5)),"disabled prediction");
                VOXY_PREDICT_TREES.setBooleanValue(false);
                VOXY_PREDICTION.setBooleanValue(true);
                tick=time;
                phase++;
            }
            case 6 -> {
                if(time-tick<10)return false;
                verify(engine);
                trees(engine,false);
                VOXY_PREDICT_TREES.setBooleanValue(true);
                tick=time;
                phase++;
            }
            case 7 -> {
                if(time-tick<10)return false;
                trees(engine,true);
                System.out.println("VOXY_SMOKE prediction L0-L4 and disable/enable passed");
                return true;
            }
        }
        return false;
    }
}
