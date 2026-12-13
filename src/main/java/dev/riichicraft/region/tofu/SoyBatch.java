package dev.riichicraft.region.tofu;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** One loaded batch per station. No wall clock or persisted player references. */
public final class SoyBatch extends BlockEntity {
    static final int SOAK = 600, GRIND = 100;
    private int beans, progress;
    private boolean water, okara;
    // Vanilla repeats held block use every four ticks. Pulses never accumulate.
    private UUID operator;
    private int driveTicks;
    private UUID finishingPlayer;
    private long lastPulse;

    public SoyBatch(BlockPos pos, BlockState state) {
        super(SoyStation.TYPE, pos, state);
    }

    private boolean tub() { return getBlockState().is(SoyStation.TUB); }
    private boolean milk() { return getBlockState().getValue(SoyStation.MILK); }
    public int progress() { return progress; }
    public int beans() { return beans; }
    public boolean hasWater() { return water; }
    public boolean hasOkara() { return okara; }
    public boolean ready() { return tub() && progress == SOAK; }
    public boolean moving() { return driveTicks > 0; }

    void use(Player player) {
        if (player.isSpectator() || !player.mayBuild()) return;
        ItemStack hand = player.getMainHandItem();
        if (tub()) useTub(player, hand);
        else useMill(player, hand);
    }

    private void useTub(Player player, ItemStack hand) {
        if (progress == SOAK && hand.isEmpty()) {
            beans = progress = 0;
            water = false;
            give(player, SoyStation.SOAKED);
            sync();
            return;
        }
        if (hand.is(TofuFarming.SEED) && beans < 4) {
            int amount = Math.min(4 - beans, hand.getCount());
            hand.consume(amount, player);
            beans += amount;
            sync();
        } else if (hand.is(Items.WATER_BUCKET) && !water) {
            water = true;
            exchange(player, Items.BUCKET);
            level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6F, 1);
            sync();
        }
        if (progress == SOAK) hint(player, "soaked");
        else if (beans < 4) hint(player, "beans", beans);
        else if (!water) hint(player, "water");
        else hint(player, "soak", (SOAK - progress + 19) / 20);
    }

    private void useMill(Player player, ItemStack hand) {
        // A held use keeps repeating after the final turn. Require a quiet gap before pickup.
        long now = level.getGameTime();
        if (player.getUUID().equals(finishingPlayer)) {
            if (hand.isEmpty() && now - lastPulse <= 5) {
                lastPulse = now;
                return;
            }
            finishingPlayer = null;
        }
        if (milk() || okara) {
            if (milk() && hand.is(Items.BUCKET)) {
                level.setBlockAndUpdate(worldPosition, getBlockState().setValue(SoyStation.MILK, false));
                exchange(player, SoyStation.RAW_MILK);
                level.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.7F, 1);
                sync();
            } else if (okara && hand.isEmpty()) {
                okara = false;
                give(player, SoyStation.OKARA);
                sync();
            } else hint(player, milk() ? "bucket" : "okara");
            return;
        }
        if (beans == 0) {
            if (hand.is(SoyStation.SOAKED)) {
                hand.consume(1, player);
                beans = 1;
                sync();
                hint(player, "turn");
            } else hint(player, "load");
            return;
        }
        if (!hand.isEmpty()) {
            hint(player, "turn");
            return;
        }
        if (operator != null && !operator.equals(player.getUUID())) {
            hint(player, "busy");
            return;
        }
        operator = player.getUUID();
        driveTicks = 4;
    }

    static void tick(Level level, BlockPos pos, BlockState state, SoyBatch batch) {
        if (batch.tub()) {
            if (batch.water && batch.beans == 4 && batch.progress < SOAK) {
                batch.progress++;
                batch.setChanged();
                if (batch.progress == SOAK) {
                    level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.5F, 1.2F);
                    batch.sync();
                }
            }
        } else if (batch.driveTicks > 0) batch.turn((ServerLevel) level, pos, state);
    }

    private void turn(ServerLevel server, BlockPos pos, BlockState state) {
        var player = server.getPlayerByUUID(operator);
        if (player == null || !player.isAlive() || player.isSpectator() || !player.getMainHandItem().isEmpty()
                || !player.isWithinBlockInteractionRange(pos, 0.5)) {
            driveTicks = 0;
            operator = null;
            sync();
            return;
        }
        progress++;
        setChanged();
        if (--driveTicks == 0) operator = null;
        if (progress % 20 == 1) {
            server.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.35F, 0.7F);
            server.sendParticles(ParticleTypes.CLOUD, pos.getX()+0.5, pos.getY()+0.75, pos.getZ()+0.5,
                    3, 0.18, 0.05, 0.18, 0.01);
        }
        if (driveTicks == 0 && progress < GRIND) hint(player, "grind", progress);
        if (progress == GRIND) {
            beans = progress = driveTicks = 0;
            operator = null;
            finishingPlayer = player.getUUID();
            lastPulse = server.getGameTime();
            okara = true;
            server.setBlockAndUpdate(pos, state.setValue(SoyStation.MILK, true));
            hint(player, "done");
        }
        sync();
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void hint(Player player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("message.riichicraft.soy." + key, args));
    }

    private static void exchange(Player player, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND,
                ItemUtils.createFilledResult(player.getMainHandItem(), player, new ItemStack(item)));
    }

    private static void give(Player player, Item item) {
        var stack = new ItemStack(item);
        if (!player.addItem(stack)) player.drop(stack, false);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server) {
            if (beans > 0) {
                var refund = tub() && progress < SOAK ? new ItemStack(TofuFarming.SEED, beans)
                        : new ItemStack(SoyStation.SOAKED);
                Block.popResource(server, pos, refund);
            }
            if (okara) Block.popResource(server, pos, new ItemStack(SoyStation.OKARA));
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("beans", beans);
        out.putInt("progress", progress);
        out.putBoolean("water", water);
        out.putBoolean("okara", okara);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        water = tub() && in.getBooleanOr("water", false);
        okara = !tub() && in.getBooleanOr("okara", false);
        beans = okara || milk() ? 0 : Math.clamp(in.getIntOr("beans", 0), 0, tub() ? 4 : 1);
        int limit = tub() ? (beans == 4 && water ? SOAK : 0) : (beans == 1 ? GRIND - 1 : 0);
        progress = Math.clamp(in.getIntOr("progress", 0), 0, limit);
        operator = finishingPlayer = null;
        driveTicks = in.getBooleanOr("moving", false) && level != null && level.isClientSide() ? 1 : 0;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = saveCustomOnly(registries);
        tag.putBoolean("moving", moving());
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
