package brewbook;

import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** A chunk of the server's brewing recipes, each as recipe JSON. */
public record RecipesPayload(boolean first, List<String> recipes) implements CustomPacketPayload {
    public static final Type<RecipesPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("brewbook", "recipes"));
    public static final StreamCodec<ByteBuf, RecipesPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, RecipesPayload::first,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), RecipesPayload::recipes,
            RecipesPayload::new);

    @Override
    public Type<RecipesPayload> type() { return TYPE; }
}
