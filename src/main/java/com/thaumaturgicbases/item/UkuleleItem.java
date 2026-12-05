package com.thaumaturgicbases.item;

import net.minecraft.world.item.UseAnim;
import net.minecraft.world.InteractionResultHolder;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.thaumaturgicbases.TBDataMaps;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * TB 1.8 ItemUkulele: hold use to play. What a ukulele does comes from its {@code thaumaturgicbases:ukulele} data map
 * entry ({@link UkuleleSong}); each pulse is paid in vis from a caster in the hotbar and playing stops when it runs dry.
 */
public class UkuleleItem extends Item {
    /** A major pentatonic scale in note-block pitch steps, so random notes always sound in key. */
    private static final int[] SCALE = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24};

    public UkuleleItem(Properties props) {
        super(props);
    }

    private static UkuleleSong song(ItemStack stack) {
        return stack.getItemHolder().getData(TBDataMaps.UKULELE);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (song(player.getItemInHand(hand)) == null) return InteractionResultHolder.fail(player.getItemInHand(hand));
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.TOOT_HORN;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksRemaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) return;
        UkuleleSong song = song(stack);
        if (song == null) return;
        int played = getUseDuration(stack, user) - ticksRemaining;
        if (played % song.noteDelay() == 0) {
            float pitch = (float) Math.pow(2.0, (SCALE[server.getRandom().nextInt(SCALE.length)] - 12) / 12.0);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), song.sound(), SoundSource.RECORDS, 1.0F, pitch);
            server.sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 1.6, player.getZ(), 1, 0.4, 0.2, 0.4, 1.0);
        }
        if (played % song.interval() != 0) return;
        if (!player.getAbilities().instabuild && !WandVisHelper.consumeSpecificFromHotbar(player, song.cost(), true)) {
            player.displayClientMessage(Component.translatable("item.thaumaturgicbases.ukulele.no_vis").withStyle(ChatFormatting.RED), true);
            player.stopUsingItem();
            return;
        }
        pulse(server, player, song);
    }

    private static void pulse(ServerLevel level, Player player, UkuleleSong song) {
        AABB area = player.getBoundingBox().inflate(song.radius());
        if (!song.allies().isEmpty()) {
            for (Player ally : level.getEntitiesOfClass(Player.class, area, p -> p.isAlive() && !p.isSpectator())) {
                song.allies().forEach(e -> ally.addEffect(new MobEffectInstance(e.id(), e.duration(), e.amplifier()), player));
            }
        }
        List<LivingEntity> monsters = level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && e instanceof Enemy);
        for (LivingEntity monster : monsters) {
            song.monsters().forEach(e -> monster.addEffect(new MobEffectInstance(e.id(), e.duration(), e.amplifier()), player));
        }
        RandomSource random = level.getRandom();
        switch (song.action()) {
            case ZAP -> {
                List<LivingEntity> targets = new ArrayList<>(monsters);
                for (int i = 0; i < song.count() && !targets.isEmpty(); i++) {
                    LivingEntity target = targets.remove(random.nextInt(targets.size()));
                    target.hurt(level.damageSources().lightningBolt(), song.damage());
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(),
                            12, 0.3, 0.5, 0.3, 0.1);
                }
            }
            case GROW -> {
                int r = (int) song.radius();
                for (int i = 0, done = 0; i < song.count() * 8 && done < song.count(); i++) {
                    BlockPos pos = player.blockPosition().offset(random.nextInt(2 * r + 1) - r, random.nextInt(5) - 2, random.nextInt(2 * r + 1) - r);
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof BonemealableBlock plant && plant.isValidBonemealTarget(level, pos, state)) {
                        if (plant.isBonemealSuccess(level, random, pos, state)) plant.performBonemeal(level, random, pos, state);
                        level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
                        done++;
                    }
                }
            }
            case BREED -> {
                List<Animal> animals = level.getEntitiesOfClass(Animal.class, area, a -> a.getAge() == 0 && a.canFallInLove());
                for (int i = 0; i < song.count() && !animals.isEmpty(); i++) {
                    animals.remove(random.nextInt(animals.size())).setInLove(player);
                }
            }
            case NONE -> {
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> out, TooltipFlag flag) {
        out.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}
