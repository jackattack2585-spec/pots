package brewbook;

import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.Recipe;

/** Server half (also runs in singleplayer): shares brewing and smithing recipes with clients that have the mod. */
public final class BrewBookServer implements ModInitializer {
    private static final Set<String> SHARED =
            Set.of("minecraft:brewing", "minecraft:smithing_transform", "minecraft:smithing_trim");
    private static boolean share = true;

    @Override
    public void onInitialize() {
        loadConfig();
        PayloadTypeRegistry.clientboundPlay().register(RecipesPayload.TYPE, RecipesPayload.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(server, handler.player));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            loadConfig();
            server.getPlayerList().getPlayers().forEach(p -> send(server, p));
        });
    }

    private static void loadConfig() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("brewbook-server.properties");
        try {
            if (Files.notExists(file)) Files.writeString(file, "shareCustomRecipes=true\n");
            Properties p = new Properties();
            try (var in = Files.newInputStream(file)) { p.load(in); }
            share = Boolean.parseBoolean(p.getProperty("shareCustomRecipes", "true").trim());
        } catch (IOException e) { System.err.println("Brew Book config: " + e); }
    }

    private static void send(MinecraftServer server, ServerPlayer player) {
        // Vanilla clients are never sent anything.
        if (!ServerPlayNetworking.canSend(player, RecipesPayload.TYPE)) return;
        List<String> out = new ArrayList<>();
        if (share) {
            var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            for (var holder : server.getRecipeManager().getRecipes()) {
                Recipe.DIRECT_CODEC.encodeStart(ops, holder.value()).result().ifPresent(json -> {
                    var type = json.getAsJsonObject().get("type");
                    if (type != null && SHARED.contains(type.getAsString())) out.add(json.toString());
                });
            }
        }
        // An empty first chunk tells the client to go back to vanilla.
        int i = 0;
        do {
            List<String> part = List.copyOf(out.subList(i, Math.min(out.size(), i + 25)));
            ServerPlayNetworking.send(player, new RecipesPayload(i == 0, part));
            i += 25;
        } while (i < out.size());
    }
}
