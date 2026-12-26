package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.crashcushion.Config;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// "Chunk ban": a block entity with over 2 MB of data (a banner with 16384 layers) kicks you every
// time its chunk is sent. The same data in a block entity packet has no limit, so allow more here.
@Mixin(targets = "net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData$BlockEntityInfo")
public abstract class ChunkBlockEntityInfoMixin {
	@ModifyExpressionValue(method = "<clinit>", at = @At(value = "FIELD", target = "Lnet/minecraft/network/codec/ByteBufCodecs;OPTIONAL_COMPOUND_TAG:Lnet/minecraft/network/codec/StreamCodec;"))
	private static StreamCodec<ByteBuf, Optional<CompoundTag>> crashcushion$biggerTags(StreamCodec<ByteBuf, Optional<CompoundTag>> original) {
		if (FabricLoader.getInstance().isModLoaded("packetfixer")) return original;
		return StreamCodec.of(original::encode, buf -> Config.chunkBanFix
			? Optional.ofNullable((CompoundTag) FriendlyByteBuf.readNbt(buf, NbtAccounter.uncompressedQuota()))
			: original.decode(buf));
	}
}
