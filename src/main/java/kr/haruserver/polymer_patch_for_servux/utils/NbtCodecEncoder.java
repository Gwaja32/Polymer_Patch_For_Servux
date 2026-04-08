package kr.haruserver.polymer_patch_for_servux.utils;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import com.mojang.datafixers.util.Pair;

import java.util.stream.Stream;

public class NbtCodecEncoder {
    private static CompoundTag selectivelyEncodeComponents(DataComponentMap componentChanges) {
        CompoundTag componentsNbt = new CompoundTag();

        for (var entry : componentChanges.stream().toList()) {
            Identifier componentId = Identifier.parse(entry.type().toString());
            Object value = entry.value();
            DataResult<? extends Tag> result = encodeComponentSafely(entry.type(), value);
            result.result().ifPresentOrElse(
                    element -> {
                        componentsNbt.put(componentId.toString(), element);
                    }, () -> {}
            );
        }
        return componentsNbt;
    }

    private static <T> DataResult<? extends Tag> encodeComponentSafely(DataComponentType<T> type, Object value) {
        Codec<T> codec = type.codec();

        if (codec == null) {
            return DataResult.error(() -> "Codec is null for component: " + type);
        }

        try {
            @SuppressWarnings("unchecked")
            T castedValue = (T) value;

            return codec.encodeStart(NbtOps.INSTANCE, castedValue);

        } catch (ClassCastException e) {
            return DataResult.error(() -> "ClassCastException during encoding for component: " + type);
        }
    }

    public static CompoundTag encodeFilamentStackSelectively(ItemStack originalStack) {
        DataComponentMap componentChanges = originalStack.getComponents();
        CompoundTag componentsNbt = selectivelyEncodeComponents(componentChanges);
        
        PacketContext context = PacketContext.orElseThrow();
        HolderLookup.Provider lookup = context.orElseThrow(PacketContext.SERVER_INSTANCE).registryAccess();

        ItemStack polymerStack = PolymerItemUtils.createItemStack(originalStack, context, lookup);
        Identifier polymerItemId = BuiltInRegistries.ITEM.getKey(polymerStack.getItem());
        CompoundTag finalPolymerNbtInput = new CompoundTag();
        finalPolymerNbtInput.putString("id", polymerItemId.toString());
        finalPolymerNbtInput.putByte("Count", (byte) polymerStack.getCount());
        if (!componentsNbt.isEmpty()) {
            finalPolymerNbtInput.put("components", componentsNbt);
        }
        DataResult<Pair<ItemStack, Tag>> rawDecodeResult = ItemStack.CODEC.decode(NbtOps.INSTANCE, finalPolymerNbtInput);
        DataResult<ItemStack> finalStackResult = rawDecodeResult.map(Pair::getFirst);
        ItemStack finalValidStack = finalStackResult.result()
                .orElseThrow(() -> new IllegalStateException("Failed to decode final NBT into valid ItemStack. Check required components."));
        CompoundTag polymerNbt = (CompoundTag) ItemStack.CODEC
                .encodeStart(NbtOps.INSTANCE, finalValidStack)
                .result()
                .orElseThrow(() -> new IllegalStateException("Final valid stack failed Codec encoding."));

        return polymerNbt;
    }
}
