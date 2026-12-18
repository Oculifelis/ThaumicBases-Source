package com.thaumaturgicbases.compat.thaumictinkerer;

import com.thaumaturgicbases.ThaumaturgicBases;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent by the client when the attack key is pressed with the awakened revolver in the main hand. */
public record FireRevolverPayload() implements CustomPacketPayload {
    public static final FireRevolverPayload INSTANCE = new FireRevolverPayload();
    public static final Type<FireRevolverPayload> TYPE = new Type<>(ThaumaturgicBases.id("fire_awakened_revolver"));
    public static final StreamCodec<ByteBuf, FireRevolverPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<FireRevolverPayload> type() {
        return TYPE;
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, FireRevolverPayload::handle);
    }

    private static void handle(FireRevolverPayload payload, IPayloadContext context) {
        AwakenedRevolverItem.attackFire(context.player());
    }
}
