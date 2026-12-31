package fakesmp;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.Objective;

public class FakeSmpClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("fakesmp", "balance"), (graphics, delta) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.level == null) return;
            Objective objective = client.level.getScoreboard().getObjective("fakesmp");
            if (objective != null) {
                Component text = objective.getDisplayName();
                String name = client.getUser().getName();
                int width = Math.max(client.font.width(name), client.font.width(text));
                int x = graphics.guiWidth() - width - 2;
                int y = graphics.guiHeight() / 2 - 10;
                // 0x4D is 30% opacity
                graphics.fill(x - 3, y - 3, graphics.guiWidth(), y + 21, 0x4D000000);
                graphics.drawString(client.font, name, x, y, 0xFFFFFFFF);
                graphics.drawString(client.font, text, x, y + 10, 0xFFFFFFFF);
            }
        });
    }
}
