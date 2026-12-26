package dev.krabs.enemyarmor.client;

import dev.krabs.enemyarmor.core.Observation;
import dev.krabs.enemyarmor.core.Projection;
import dev.krabs.enemyarmor.core.Seen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Turns the players the client can currently see into observations for the tracker. */
final class Scanner {
    private static final EquipmentSlot[] SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Map<UUID, Integer> LAST_HURT = new HashMap<>();

    static void scan(Minecraft client) {
        List<Observation> seen = new ArrayList<>();
        Vec3 eye = client.player.getEyePosition();
        float yaw = client.player.getYRot(), pitch = client.player.getXRot();
        UUID best = null;
        double bestAngle = KrabsClient.config.targetAngleDegrees;

        for (AbstractClientPlayer other : client.level.players()) {
            if (other == client.player || other.isSpectator() || other.isInvisibleTo(client.player)) continue;
            // Server NPCs are usually absent from the player list.
            if (client.getConnection() == null || client.getConnection().getPlayerInfo(other.getUUID()) == null) continue;
            double distance = client.player.distanceTo(other);
            if (distance > KrabsClient.config.trackingDistance) continue;

            Seen[] pieces = new Seen[4];
            for (int i = 0; i < 4; i++) pieces[i] = read(other.getItemBySlot(SLOTS[i]));

            int hurt = other.hurtTime;
            boolean newHit = hurt > LAST_HURT.getOrDefault(other.getUUID(), 0) && someoneInReach(client, other);
            LAST_HURT.put(other.getUUID(), hurt);
            boolean attacking = other.swinging && other.distanceTo(client.player) < 5;

            seen.add(new Observation(other.getUUID(), other.getName().getString(), distance, newHit, attacking, pieces));

            Vec3 d = other.position().add(0, other.getBbHeight() * 0.6, 0).subtract(eye);
            double angle = Projection.angleTo(d.x, d.y, d.z, yaw, pitch);
            if (angle < bestAngle && client.player.hasLineOfSight(other)) {
                bestAngle = angle;
                best = other.getUUID();
            }
        }
        KrabsClient.target = best;
        KrabsClient.TRACKER.update(seen, System.currentTimeMillis());
    }

    private static boolean someoneInReach(Minecraft client, AbstractClientPlayer victim) {
        for (AbstractClientPlayer p : client.level.players())
            if (p != victim && !p.isSpectator() && p.distanceTo(victim) < 5) return true;
        return false;
    }

    private static Seen read(ItemStack stack) {
        if (stack.isEmpty() || stack.is(Items.ELYTRA) || !stack.isDamageableItem()) return Seen.EMPTY;
        boolean mending = false;
        int unbreaking = 0;
        for (var entry : stack.getEnchantments().entrySet()) {
            Holder<Enchantment> e = entry.getKey();
            if (e.is(Enchantments.MENDING)) mending = true;
            if (e.is(Enchantments.UNBREAKING)) unbreaking = entry.getIntValue();
        }
        return new Seen(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                stack.getDamageValue(), stack.getMaxDamage(), mending, unbreaking);
    }
}
