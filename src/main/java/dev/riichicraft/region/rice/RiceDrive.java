package dev.riichicraft.region.rice;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class RiceDrive extends BlockEntity {
    // Common units preserve fractional work when switching between 100 and 160 tick drives.
    private static final int STEP = 800;
    private static final int CAPACITY = 16;
    private int grain, brown, white, work;
    private boolean polish = true;
    private UUID operator;
    private int pulse;
    private int speed;
    private long since;
    private int phase;

    public RiceDrive(BlockPos pos, BlockState state) {
        super(RiceMachine.TYPE, pos, state);
    }

    public int work() { return work; }
    public int brown() { return brown; }
    public int white() { return white; }
    public int grain() { return grain; }
    public int speed() { return speed; }

    private boolean wheel() { return getBlockState().is(RiceMachine.WHEEL); }
    private Direction.Axis axis() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_AXIS); }

    static boolean clear(Level level, BlockPos hub, Direction.Axis axis) {
        var across = axis == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            if (i == 0 && j == 0) continue;
            var p = hub.relative(across, i).above(j);
            if (level.isOutsideBuildHeight(p) || !level.hasChunkAt(p)) return false;
            var state = level.getBlockState(p);
            if (!state.isAir() && !(j == -1 && state.is(Blocks.WATER))) return false;
        }
        return true;
    }

    private int current() {
        var p = worldPosition.below();
        var water = level.getFluidState(p);
        if (!water.is(Fluids.FLOWING_WATER) || !level.getBlockState(p).is(Blocks.WATER)) return 0;
        // Vanilla flow samples the immediate neighbours. Do not wake a missing chunk.
        for (var side : Direction.Plane.HORIZONTAL)
            if (!level.hasChunkAt(p.relative(side))) return 0;
        var flow = water.getFlow(level,p);
        double tangent = axis() == Direction.Axis.Z ? flow.x : -flow.z;
        if (Math.abs(tangent) < 0.01 || !clear(level,worldPosition,axis())) return 0;
        return tangent > 0 ? 1 : -1;
    }

    private boolean powered() {
        for (var side : Direction.Plane.HORIZONTAL) {
            var p = worldPosition.relative(side);
            if (!level.hasChunkAt(p)) continue;
            var state = level.getBlockState(p);
            if (state.is(RiceMachine.WHEEL) && state.getValue(BlockStateProperties.HORIZONTAL_AXIS) == side.getAxis()
                    && level.getBlockEntity(p) instanceof RiceDrive rotor && rotor.speed != 0) return true;
        }
        return false;
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
    }

    private void motion(int next) {
        if (speed == next) return;
        long now = level.getGameTime();
        phase = (int)Math.floorMod(phase + (now - since) * speed, 360L);
        since = now;
        speed = next;
        sync();
    }

    public float angle(float partial) {
        return phase + ((level.getGameTime() - since) % 360 + partial) * speed;
    }

    private void hint(Player player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("message.riichicraft.millrice." + key,args));
    }

    void use(Player player) {
        if (!player.mayBuild() || player.isSpectator()) return;
        if (wheel()) {
            hint(player,speed == 0 ? "still" : "turning");
            return;
        }
        var hand = player.getMainHandItem();
        if (hand.isEmpty() && player.isShiftKeyDown()) {
            if (work != 0 || pulse != 0) hint(player,"locked");
            else {
                polish = !polish;
                hint(player,polish ? "white" : "brown");
                sync();
            }
            return;
        }
        if (!hand.isEmpty()) {
            if (!hand.is(RiceFarming.GRAIN) && !(polish && hand.is(RiceMachine.BROWN))) {
                hint(player,"load");
                return;
            }
            if (hand.is(RiceMachine.BROWN) && work > 0 && brown == 0) {
                hint(player,"locked");
                return;
            }
            if (grain + brown + white >= CAPACITY) {
                hint(player,"full");
                return;
            }
            if (hand.is(RiceFarming.GRAIN)) grain++;
            else brown++;
            hand.consume(1,player);
            sync();
        } else if (white > 0 || (!polish && brown > 0)) {
            var stack = white > 0 ? new ItemStack(RiceMachine.WHITE,white) : new ItemStack(RiceMachine.BROWN,brown);
            if (white > 0) white = 0;
            else brown = 0;
            if (!player.addItem(stack)) player.drop(stack,false);
            sync();
            return;
        } else if (grain == 0 && brown == 0) {
            hint(player,"load");
            return;
        } else if (!powered()) {
            if (operator != null && !operator.equals(player.getUUID())) {
                hint(player,"busy");
                return;
            }
            operator = player.getUUID();
            pulse = 4;
        }
        hint(player,polish ? "fine" : "coarse",grain,brown,white,work / 8);
    }

    private boolean cranking(ServerLevel server) {
        if (operator == null) return false;
        var player = server.getPlayerByUUID(operator);
        boolean active = player != null && player.isAlive() && player.mayBuild() && !player.isSpectator()
                && player.getMainHandItem().isEmpty() && player.isWithinBlockInteractionRange(worldPosition,0.5);
        if (!active || --pulse <= 0) {
            operator = null;
            pulse = 0;
        }
        return active;
    }

    static void tick(Level level, BlockPos pos, BlockState state, RiceDrive drive) {
        if (drive.wheel()) {
            if ((level.getGameTime() + pos.asLong()) % 5 == 0) drive.motion(2 * drive.current());
            return;
        }
        drive.process((ServerLevel)level);
    }

    private void process(ServerLevel server) {
        boolean manual = cranking(server);
        if (grain == 0 && (!polish || brown == 0)) {
            motion(0);
            return;
        }
        int rate = powered() ? 5 : manual ? 8 : 0;
        motion(rate);
        if (rate == 0) return;
        if (work / 200 != (work + rate) / 200)
            server.playSound(null,worldPosition,SoundEvents.WOODEN_TRAPDOOR_CLOSE,SoundSource.BLOCKS,0.35F,0.75F);
        work += rate;
        setChanged();
        if (work < STEP) return;
        work = 0;
        if (polish && brown > 0) {
            brown--;
            white++;
        } else {
            grain--;
            brown++;
        }
        sync();
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server && !wheel()) {
            drop(server,RiceFarming.GRAIN,grain);
            drop(server,RiceMachine.BROWN,brown);
            drop(server,RiceMachine.WHITE,white);
        }
        super.preRemoveSideEffects(pos,state);
    }

    private void drop(ServerLevel server, Item item, int count) {
        if (count > 0) Block.popResource(server,worldPosition,new ItemStack(item,count));
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("grain",grain);
        out.putInt("brown",brown);
        out.putInt("white",white);
        out.putInt("work",work);
        out.putBoolean("polish",polish);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        grain = Math.clamp(in.getIntOr("grain",0),0,CAPACITY);
        brown = Math.clamp(in.getIntOr("brown",0),0,CAPACITY-grain);
        white = Math.clamp(in.getIntOr("white",0),0,CAPACITY-grain-brown);
        polish = in.getBooleanOr("polish",true);
        work = grain > 0 || polish && brown > 0 ? Math.clamp(in.getIntOr("work",0),0,STEP-1) : 0;
        operator = null;
        pulse = 0;
        speed = in.getIntOr("speed",0);
        since = in.getLongOr("since",0);
        phase = in.getIntOr("phase",0);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = saveCustomOnly(registries);
        tag.putInt("speed",speed);
        tag.putLong("since",since);
        tag.putInt("phase",phase);
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
