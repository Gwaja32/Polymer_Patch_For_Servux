package kr.haruserver.polymer_patch_for_servux.utils;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class PolymerItemConverter {
    // 최대 5,000개의 아이템 변환 결과 캐싱 (서버 메모리 상황에 따라 조절 가능)
    private static final Map<String, NbtCompound> CONVERSION_CACHE = new ConcurrentHashMap<>();
    private static final int MAX_CACHE_SIZE = 5000;

    public static void walkAndConvert(NbtElement element) {
        if (element instanceof NbtCompound compound) {
            if (compound.contains("id")) {
                String id = String.valueOf(compound.getString("id"));

                // Optional wrapper 제거 (안전장치)
                if (id.startsWith("Optional[")) {
                    id = id.substring(9, id.length() - 1);
                }

                if (!id.startsWith("minecraft:")) {
                    applyConvertedNbt(compound, id);
                    return;
                }
            }

            for (String key : new ArrayList<>(compound.getKeys())) {
                walkAndConvert(compound.get(key));
            }
        } else if (element instanceof NbtList list) {
            for (NbtElement child : list) {
                walkAndConvert(child);
            }
        }
    }

    private static void applyConvertedNbt(NbtCompound itemNbt, String originalId) {
        // 1. 캐시 확인
        NbtCompound cached = CONVERSION_CACHE.get(originalId);

        if (cached != null) {
            replaceNbtData(itemNbt, cached);
            return;
        }

        // 2. 캐시 없으면 변환 진행
        try {
            ItemStack originalStack = new ItemStack(Registries.ITEM.get(Identifier.of(originalId)));
            NbtCompound safeNbt = NbtCodecEncoder.encodeFilamentStackSelectively(originalStack);

            // 3. 결과 캐싱 (Count와 Slot 제외한 순수 아이템 데이터만)
            NbtCompound toCache = safeNbt.copy();
            toCache.remove("count");
            toCache.remove("Slot");

            // 캐시 크기 관리
            if (CONVERSION_CACHE.size() >= MAX_CACHE_SIZE) {
                CONVERSION_CACHE.clear(); // 간단하게 비우거나 LRU 로직 추가 가능
            }
            CONVERSION_CACHE.put(originalId, toCache);

            replaceNbtData(itemNbt, safeNbt);
        } catch (Exception e) {
            // 실패 시 최소한의 바닐라 아이템으로 강제 고정
            itemNbt.putString("id", "minecraft:barrier");
        }
    }

    private static void replaceNbtData(NbtCompound target, NbtCompound source) {
        NbtElement slot = target.get("Slot");
        NbtElement count = target.get("count");
        if (count == null) count = target.get("Count");

        target.getKeys().clear();
        for (String key : source.getKeys()) {
            target.put(key, source.get(key).copy());
        }

        // 개수와 슬롯 정보 복구
        if (slot != null) target.put("Slot", slot);
        if (count != null) target.put(count instanceof net.minecraft.nbt.NbtByte ? "Count" : "count", count);
    }
}