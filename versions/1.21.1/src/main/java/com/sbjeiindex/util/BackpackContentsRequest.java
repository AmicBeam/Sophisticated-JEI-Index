package com.sbjeiindex.util;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import javax.annotation.Nullable;
import java.lang.reflect.Constructor;
import java.util.Arrays;

/** Adapts the old UUID-based payloads and the newer payloads with an equipment slot reference. */
record BackpackContentsRequest(
    Constructor<?> payload,
    @Nullable Constructor<?> itemReference,
    int equipmentHandler
) {
    static BackpackContentsRequest find(Class<?> payloadClass, Class<?>... legacyParameters)
        throws ReflectiveOperationException {
        try {
            return new BackpackContentsRequest(payloadClass.getConstructor(legacyParameters), null, 0);
        } catch (NoSuchMethodException e) {
            Class<?> referenceClass = Class.forName("net.p3pp3rf1y.sophisticatedcore.network.ItemStackReference");
            Class<?>[] parameters = Arrays.copyOf(legacyParameters, legacyParameters.length + 1);
            parameters[legacyParameters.length] = referenceClass;
            return new BackpackContentsRequest(
                payloadClass.getConstructor(parameters),
                referenceClass.getConstructor(int.class, int.class, String.class, String.class),
                referenceClass.getField("EQUIPMENT_HANDLER").getInt(null)
            );
        }
    }

    CustomPacketPayload create(String handlerName, String identifier, int slot, Object... legacyArguments)
        throws ReflectiveOperationException {
        Object[] arguments = legacyArguments;
        if (itemReference != null) {
            arguments = Arrays.copyOf(legacyArguments, legacyArguments.length + 1);
            arguments[legacyArguments.length] = itemReference.newInstance(equipmentHandler, slot, handlerName, identifier);
        }
        return (CustomPacketPayload) payload.newInstance(arguments);
    }
}
