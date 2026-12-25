package com.bhhorses.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** Lets one item look like many: a stack naming {@code ns:path} uses the model {@code ns:item/<folder>/path}. */
final class KindItemModel extends BakedModelWrapper<BakedModel> {

    private final ItemOverrides overrides;

    KindItemModel(BakedModel plain, String folder, Supplier<DataComponentType<ResourceLocation>> component) {
        super(plain);
        overrides = new ItemOverrides() {
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
                ResourceLocation id = stack.get(component.get());
                if (id == null) {
                    return plain;
                }
                ModelManager models = Minecraft.getInstance().getModelManager();
                BakedModel own = models.getModel(ModelResourceLocation.standalone(id.withPrefix("item/" + folder + "/")));
                return own == models.getMissingModel() ? plain : own;
            }
        };
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }
}
