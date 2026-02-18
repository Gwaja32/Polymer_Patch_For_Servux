package kr.haruserver.polymer_patch_for_servux.mixin;

import kr.haruserver.polymer_patch_for_servux.utils.PolymerItemConverter;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.network.PacketByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PacketByteBuf.class)
public abstract class MixinPacketByteBuf {
    @Shadow public abstract PacketByteBuf writeNbt(NbtElement nbt);

    @Unique
    private static final ThreadLocal<Boolean> PATCH_LOCK = ThreadLocal.withInitial(() -> false);

    @Inject(method = "writeNbt", at = @At("HEAD"), cancellable = true)
    private void onWriteNbt(NbtElement nbt, CallbackInfoReturnable<PacketByteBuf> cir) {
        if (PATCH_LOCK.get()) return;
        if (!(nbt instanceof NbtCompound compound)) return;

        if (compound.contains("_polymer_patch_for_servux_")) {
            PATCH_LOCK.set(true);
            try {
                // 원본 데이터를 복제하여 서버 측 원본 데이터 오염 방지
                NbtCompound workCopy = compound.copy();
                workCopy.remove("_polymer_patch_for_servux_");

                // 아이템 변환 (캐시 활용)
                PolymerItemConverter.walkAndConvert(workCopy);

                // 가공된 NBT 전송
                this.writeNbt(workCopy);

                cir.setReturnValue((PacketByteBuf) (Object) this);
                cir.cancel();
            } catch (Exception e) {
                // 에러 발생 시 로그 없이 조용히 기본 데이터 전송 시도
                PATCH_LOCK.set(false);
            } finally {
                PATCH_LOCK.set(false);
            }
        }
    }
}