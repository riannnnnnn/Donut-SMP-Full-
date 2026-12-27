package fakesmp;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public class FakeSmpClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("fakesmp", "balance"), (graphics, delta) -> {
            String text = FakeSmp.hud;
            if (text != null) {
                Minecraft client = Minecraft.getInstance();
                String name = client.getUser().getName();
                int width = Math.max(client.font.width(name), client.font.width(text));
                int x = graphics.guiWidth() - width - 2;
                int y = graphics.guiHeight() / 2 - 10;
                // 0x80 is 50% opacity
                graphics.fill(x - 3, y - 3, graphics.guiWidth(), y + 21, 0x80000000);
                graphics.drawString(client.font, name, x, y, 0xFFFFFFFF);
                graphics.drawString(client.font, text, x, y + 10, 0xFFFFFFFF);
            }
        });
    }
}
