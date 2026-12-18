package dev.riichicraft.region.rice;

import dev.riichicraft.test.ConnectedTestPlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import static dev.riichicraft.region.tofu.SoyStationGameTests.use;

public final class RiceDriveTests {
    private static void advance(ServerLevel level, RiceDrive drive, int ticks) {
        for (int i = 0; i < ticks; i++)
            RiceDrive.tick(level,drive.getBlockPos(),drive.getBlockState(),drive);
    }

    @GameTest
    public void manualAndRefunds(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(1,2,1));
        level.setBlockAndUpdate(p,RiceMachine.MILL.defaultBlockState());
        var mill = (RiceDrive)level.getBlockEntity(p);
        try (var one = new ConnectedTestPlayer(level.getServer(),level,p,"Miller");
             var two = new ConnectedTestPlayer(level.getServer(),level,p,"Helper")) {
            var a = one.player();
            var b = two.player();
            a.setGameMode(GameType.SURVIVAL);
            b.setGameMode(GameType.SURVIVAL);
            var stack = new ItemStack(RiceFarming.GRAIN,4);
            for (int i=0;i<3;i++) use(a,p,stack);
            h.assertTrue(stack.getCount()==1 && mill.grain()==3,"One grain per use");
            use(a,p,ItemStack.EMPTY);
            advance(level,mill,2);
            use(b,p,ItemStack.EMPTY);
            advance(level,mill,25);
            h.assertTrue(mill.work()==32,"One operator and no idle progress");
            use(a,p,new ItemStack(RiceMachine.BROWN));
            h.assertTrue(mill.brown()==0,"Cannot divert partial hulling work");
            for(int i=1;i<25;i++) {
                use(b,p,ItemStack.EMPTY);
                advance(level,mill,4);
            }
            h.assertTrue(mill.grain()==2 && mill.brown()==1 && mill.white()==0,"One hand-cranked stage");
            for(int i=0;i<25;i++) {
                use(b,p,ItemStack.EMPTY);
                advance(level,mill,4);
            }
            h.assertTrue(mill.grain()==2 && mill.brown()==0 && mill.white()==1,"White rice after polishing");
            use(b,p,ItemStack.EMPTY);
            h.assertTrue(mill.white()==0 && b.getInventory().contains(new ItemStack(RiceMachine.WHITE)),"Collect rice");
            a.setShiftKeyDown(true);
            use(a,p,ItemStack.EMPTY);
            a.setShiftKeyDown(false);
            for(int i=0;i<25;i++) {
                use(b,p,ItemStack.EMPTY);
                advance(level,mill,4);
            }
            advance(level,mill,300);
            h.assertTrue(mill.grain()==1 && mill.brown()==1 && mill.white()==0,"Stop after hulling");
            level.destroyBlock(p,true);
            var drops = level.getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(0.9));
            for(var item : java.util.List.of(RiceFarming.GRAIN,RiceMachine.BROWN,RiceMachine.MILL.asItem()))
                h.assertTrue(drops.stream().map(ItemEntity::getItem).filter(s -> s.is(item))
                        .mapToInt(ItemStack::getCount).sum()==1,"Refund current material once "+item);
        }
        h.succeed();
    }
}
