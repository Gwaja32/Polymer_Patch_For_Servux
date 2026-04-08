package kr.haruserver.polymer_patch_for_servux.mixin;

import kr.haruserver.polymer_patch_for_servux.utils.PolymerItemConverter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FriendlyByteBuf.class)
public abstract class MixinPacketByteBuf {
    @Shadow public abstract FriendlyByteBuf writeNbt(Tag nbt);

    @Unique
    private static final ThreadLocal<Boolean> PATCH_LOCK = ThreadLocal.withInitial(() -> false);

    @Inject(method = "writeNbt", at = @At("HEAD"), cancellable = true)
    private void onWriteNbt(Tag nbt, CallbackInfoReturnable<FriendlyByteBuf> cir) {
        if (PATCH_LOCK.get()) return;
        if (!(nbt instanceof CompoundTag compound)) return;

        if (compound.contains("_polymer_patch_for_servux_")) {
            PATCH_LOCK.set(true);
            try {
                // 원본 데이터를 복제하여 서버 측 원본 데이터 오염 방지
                CompoundTag workCopy = compound.copy();
                workCopy.remove("_polymer_patch_for_servux_");

                // 아이템 변환 (캐시 활용)
                PolymerItemConverter.walkAndConvert(workCopy);

                // 가공된 NBT 전송
                this.writeNbt(workCopy);

                cir.setReturnValue((FriendlyByteBuf) (Object) this);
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