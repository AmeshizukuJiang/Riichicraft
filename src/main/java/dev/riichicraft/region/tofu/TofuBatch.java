package dev.riichicraft.region.tofu;

import dev.riichicraft.region.rice.RiceMachine;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class TofuBatch extends BlockEntity {
    public enum Stage {
        EMPTY(0), HEATING(400), COOKED(0), SETTING(200), CURDS(0), PRESSING(100), FIRM(0),
        BROWN(0), WHITE(0), STEAMING(400), RICE(0);
        final int ticks;
        Stage(int ticks) { this.ticks = ticks; }
    }

    private Stage stage = Stage.EMPTY;
    private int elapsed;
    private UUID operator, finisher;
    private int remaining;
    private long lastUse;

    public TofuBatch(BlockPos pos, BlockState state) {
        super(TofuStation.TYPE, pos, state);
    }

    public Stage stage() { return stage; }
    public int elapsed() { return elapsed; }
    private boolean pot() { return getBlockState().is(TofuStation.POT); }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void enter(Stage next) {
        stage = next;
        elapsed = remaining = 0;
        operator = null;
        sync();
    }

    private boolean heated() {
        return CampfireBlock.isLitCampfire(level.getBlockState(worldPosition.below()));
    }

    void use(Player player) {
        if (!player.mayBuild() || player.isSpectator()) return;
        var hand = player.getMainHandItem();
        if (pot()) usePot(player, hand);
        else usePress(player, hand);
    }

    private void usePot(Player player, ItemStack hand) {
        switch (stage) {
            case EMPTY -> {
                if (hand.is(RiceMachine.BROWN) || hand.is(RiceMachine.WHITE)) {
                    enter(hand.is(RiceMachine.BROWN) ? Stage.BROWN : Stage.WHITE);
                    hand.consume(1, player);
                    hint(player, "water");
                    return;
                }
                if (!hand.is(SoyStation.RAW_MILK) && !hand.is(TofuStation.MILK)) {
                    hint(player, "pour");
                    return;
                }
                enter(hand.is(TofuStation.MILK) ? Stage.COOKED : Stage.HEATING);
                exchange(player, new ItemStack(Items.BUCKET));
                level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6F, 1);
                if (stage == Stage.COOKED) hint(player, "cooked");
                else hint(player, heated() ? "heat" : "cold", 20);
            }
            case BROWN, WHITE -> {
                if (hand.is(Items.WATER_BUCKET)) {
                    enter(Stage.STEAMING);
                    exchange(player, new ItemStack(Items.BUCKET));
                    hint(player, heated() ? "steam" : "cold", secondsLeft());
                } else if (hand.isEmpty()) {
                    give(player, new ItemStack(stage == Stage.BROWN ? RiceMachine.BROWN : RiceMachine.WHITE));
                    enter(Stage.EMPTY);
                } else hint(player, "water");
            }
            case STEAMING -> hint(player, heated() ? "steam" : "cold", secondsLeft());
            case RICE -> {
                if (!hand.isEmpty()) hint(player, "rice");
                else {
                    enter(Stage.EMPTY);
                    give(player, new ItemStack(RiceMachine.RICE));
                }
            }
            case HEATING -> hint(player, heated() ? "heat" : "cold", secondsLeft());
            case COOKED -> {
                if (hand.is(Items.BUCKET)) {
                    enter(Stage.EMPTY);
                    exchange(player, new ItemStack(TofuStation.MILK));
                    level.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.7F, 1);
                } else if (hand.is(TofuStation.STARTER)) {
                    hand.consume(1, player);
                    enter(Stage.SETTING);
                    hint(player, "set", secondsLeft());
                } else hint(player, "cooked");
            }
            case SETTING -> hint(player, "set", secondsLeft());
            case CURDS -> {
                if (!hand.isEmpty()) hint(player, "collect");
                else {
                    enter(Stage.EMPTY);
                    give(player, new ItemStack(TofuStation.SOFT, 2));
                }
            }
            default -> throw new IllegalStateException("Press state in pot");
        }
    }

    private int secondsLeft() { return (stage.ticks - elapsed + 19) / 20; }

    private void usePress(Player player, ItemStack hand) {
        switch (stage) {
            case EMPTY -> {
                if (!hand.is(TofuStation.SOFT)) {
                    hint(player, "load");
                    return;
                }
                hand.consume(1, player);
                enter(Stage.PRESSING);
                hint(player, "push");
            }
            case PRESSING -> {
                if (!hand.isEmpty()) hint(player, "push");
                else if (operator != null && !operator.equals(player.getUUID())) hint(player, "busy");
                else {
                    operator = player.getUUID();
                    remaining = 4;
                }
            }
            case FIRM -> {
                // Ignore continued vanilla use pulses until the finishing player releases.
                long now = level.getGameTime();
                if (player.getUUID().equals(finisher) && now - lastUse <= 5) {
                    lastUse = now;
                    return;
                }
                if (!hand.isEmpty()) hint(player, "collect");
                else {
                    enter(Stage.EMPTY);
                    give(player, new ItemStack(TofuStation.FIRM));
                }
            }
            default -> throw new IllegalStateException("Pot state in press");
        }
    }

    static void tick(Level level, BlockPos pos, BlockState state, TofuBatch batch) {
        if (batch.stage == Stage.PRESSING && batch.remaining > 0) batch.press((ServerLevel) level);
        else if (batch.stage == Stage.SETTING || (batch.stage == Stage.HEATING || batch.stage == Stage.STEAMING) && batch.heated())
            batch.cook((ServerLevel) level);
    }

    private void cook(ServerLevel server) {
        var p = worldPosition;
        elapsed++;
        setChanged();
        if ((stage == Stage.HEATING || stage == Stage.STEAMING) && elapsed % 10 == 0) {
            server.sendParticles(ParticleTypes.WHITE_SMOKE, p.getX()+0.5, p.getY()+0.72, p.getZ()+0.5,
                    2, 0.18, 0.03, 0.18, 0.015);
            if (elapsed % 40 == 0)
                server.playSound(null, p, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.6F, 1);
        }
        if (elapsed == stage.ticks) {
            enter(switch (stage) {
                case HEATING -> Stage.COOKED;
                case STEAMING -> Stage.RICE;
                case SETTING -> Stage.CURDS;
                default -> throw new IllegalStateException("Unexpected cooking stage " + stage);
            });
            server.playSound(null, p, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.55F, 1.3F);
        }
    }

    private void press(ServerLevel server) {
        var player = server.getPlayerByUUID(operator);
        if (player == null || !player.isAlive() || !player.mayBuild() || player.isSpectator()
                || !player.getMainHandItem().isEmpty() || !player.isWithinBlockInteractionRange(worldPosition, 0.5)) {
            operator = null;
            remaining = 0;
            return;
        }
        if (--remaining == 0) operator = null;
        elapsed++;
        if (elapsed % 25 == 0)
            server.playSound(null, worldPosition, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.45F, 0.8F);
        if (elapsed == stage.ticks) {
            finisher = player.getUUID();
            lastUse = server.getGameTime();
            enter(Stage.FIRM);
            hint(player, "done");
        } else {
            if (remaining == 0) hint(player, "press", elapsed);
            sync();
        }
    }

    private static void hint(Player player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("message.riichicraft.kitchen." + key, args));
    }

    private static void exchange(Player player, ItemStack result) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemUtils.createFilledResult(player.getMainHandItem(), player, result));
    }

    private static void give(Player player, ItemStack stack) {
        if (!player.addItem(stack)) player.drop(stack, false);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (!pot() && level instanceof ServerLevel server && stage != Stage.EMPTY)
            Block.popResource(server, pos, new ItemStack(stage == Stage.FIRM ? TofuStation.FIRM : TofuStation.SOFT));
        super.preRemoveSideEffects(pos, state);
    }

    private void restore(String name, int progress) {
        Stage saved;
        try { saved = Stage.valueOf(name); }
        catch (IllegalArgumentException invalid) { saved = Stage.EMPTY; }
        boolean pressState = saved == Stage.PRESSING || saved == Stage.FIRM;
        stage = pressState == pot() ? Stage.EMPTY : saved;
        elapsed = Math.clamp(progress, 0, Math.max(0, stage.ticks - 1));
        operator = finisher = null;
        remaining = 0;
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("stage", stage.name());
        out.putInt("elapsed", elapsed);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        restore(in.getStringOr("stage", "EMPTY"), in.getIntOr("elapsed", 0));
    }

    // Only pot loot copies these two fields. Never carry players or the press input.
    @Override protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (!pot() || stage == Stage.EMPTY) return;
        var tag = new CompoundTag();
        tag.putString("stage", stage.name());
        tag.putInt("elapsed", elapsed);
        builder.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        var data = components.get(DataComponents.CUSTOM_DATA);
        if (pot() && data != null) {
            var tag = data.copyTag();
            restore(tag.getStringOr("stage", "EMPTY"), tag.getIntOr("elapsed", 0));
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
