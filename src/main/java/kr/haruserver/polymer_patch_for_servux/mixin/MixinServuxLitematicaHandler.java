package kr.haruserver.polymer_patch_for_servux.mixin;

import fi.dy.masa.servux.network.IServerPayloadData;
import fi.dy.masa.servux.network.packet.ServuxLitematicaHandler;
import fi.dy.masa.servux.network.packet.ServuxLitematicaPacket;
import fi.dy.masa.servux.util.data.tag.CompoundData;
import fi.dy.masa.servux.util.data.tag.converter.DataConverterNbt;
import kr.haruserver.polymer_patch_for_servux.utils.PolymerItemConverter;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

@Mixin(value = ServuxLitematicaHandler.class, remap = false)
public class MixinServuxLitematicaHandler {

    @Inject(method = "encodeServerData", at = @At("HEAD"))
    private <P extends IServerPayloadData> void beforeEncode(ServerPlayer player, P data, CallbackInfo ci) {
        if (!(data instanceof ServuxLitematicaPacket packet)) return;

        try {
            CompoundData compoundData = packet.getCompound();
            if (compoundData == null || compoundData.isEmpty()) return;

            // 1. Servux의 CompoundData를 바닐라 CompoundTag로 변환
            CompoundTag vanillaTag = DataConverterNbt.toVanillaCompound(compoundData);
            if (vanillaTag == null || vanillaTag.isEmpty()) return;

            // 2. 우리가 만든 폴리머/필라멘트 변환기 태우기 (캐시 활용)
            PolymerItemConverter.walkAndConvert(vanillaTag, player);

            // 3. 변환된 바닐라 태그를 다시 Servux 전용 CompoundData로 역변환
            CompoundData convertedData = DataConverterNbt.fromVanillaCompound(vanillaTag);
            if (convertedData == null) return;

            // 4. 패킷 내부의 nbt 필드에 강제로 덮어씌우기
            for (Field field : packet.getClass().getDeclaredFields()) {
                if (CompoundData.class.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    field.set(packet, convertedData);
                    break;
                }
            }

        } catch (Exception ignored) {}
    }
}