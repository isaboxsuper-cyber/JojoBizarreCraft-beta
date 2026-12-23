package com.jojomod;

import com.jojomod.entity.StandEntity;
import com.jojomod.entity.ZeppeliEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, JojoMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<ZeppeliEntity>> ZEPPELI = ENTITIES.register("zeppeli",
            () -> EntityType.Builder.of(ZeppeliEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build("zeppeli"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.jojomod.entity.DioKnifeEntity>> DIO_KNIFE = ENTITIES.register("dio_knife",
            () -> EntityType.Builder.<com.jojomod.entity.DioKnifeEntity>of(com.jojomod.entity.DioKnifeEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build("dio_knife"));

    /** O corpo visivel do Stand (segue o dono, nao e salvo no mundo). */
    public static final DeferredHolder<EntityType<?>, EntityType<StandEntity>> STAND = ENTITIES.register("stand",
            () -> EntityType.Builder.<StandEntity>of(StandEntity::new, MobCategory.MISC)
                    .sized(0.5F, 1.8F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .noSave()
                    .fireImmune()
                    .build("stand"));
}
