package com.jojomod.entity;

import com.jojomod.ModEntities;
import com.jojomod.ModItems;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Faca arremessavel do Dio. */
public class DioKnifeEntity extends ThrowableItemProjectile {
    public DioKnifeEntity(EntityType<? extends DioKnifeEntity> type, Level level) {
        super(type, level);
    }

    public DioKnifeEntity(Level level, LivingEntity owner) {
        super(ModEntities.DIO_KNIFE.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.DIO_KNIFE.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.015D;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level().isClientSide) return;
        Entity target = result.getEntity();
        Entity owner = getOwner();
        if (target == owner) return;
        target.hurt(damageSources().thrown(this, owner), 6.0F);
        discard();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level().isClientSide || isRemoved()) return;
        if (result.getType() == HitResult.Type.BLOCK) {
            level().addFreshEntity(new ItemEntity(level(), getX(), getY(), getZ(), new ItemStack(ModItems.DIO_KNIFE.get())));
            discard();
        }
    }
}
