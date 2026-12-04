/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor;

import com.cobblemon.mod.common.client.gui.summary.Summary;
import com.fishyumc.teamadvisor.config.AdvisorConfig;
import com.fishyumc.teamadvisor.gui.AdvisorScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.fishyumc.teamadvisor.net.SpawnInfo;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public class TeamAdvisorClient implements ClientModInitializer {
    public static final String MOD_ID = "teamadvisor";
    private static final ResourceLocation BUTTON_SPRITE = ResourceLocation.fromNamespaceAndPath(MOD_ID, "advisor_button");

    private static KeyMapping openKey;

    @Override
    public void onInitializeClient() {
        AdvisorConfig.load();

        ClientPlayNetworking.registerGlobalReceiver(SpawnInfo.TYPE, (payload, ctx) -> SpawnCache.put(payload));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> SpawnCache.clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SpawnCache.clear());

        openKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.teamadvisor.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, "key.categories.teamadvisor"));

        // Only a cheap key check each tick; all analysis work happens when the screen is opened.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                if (client.player != null && client.screen == null) {
                    client.setScreen(new AdvisorScreen(null));
                }
            }
        });

        // A small button on Cobblemon's party summary screen, outside its frame (bottom-left corner),
        // so it never overlaps buttons other mods place along the top or right edge.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof Summary)) return;
            int left = (width - Summary.BASE_WIDTH) / 2;
            int top = (height - Summary.BASE_HEIGHT) / 2;
            SpriteIconButton button = SpriteIconButton.builder(
                            I18n.tr("teamadvisor.button.open"),
                            b -> openFrom(screen), true)
                    .sprite(BUTTON_SPRITE, 16, 16)
                    .size(20, 20)
                    .build();
            button.setPosition(left - 24, top + Summary.BASE_HEIGHT - 20);
            button.setTooltip(Tooltip.create(I18n.tr("teamadvisor.button.tooltip", openKey.getTranslatedKeyMessage())));
            Screens.getButtons(screen).add(button);
        });
    }

    private static void openFrom(Screen parent) {
        Minecraft.getInstance().setScreen(new AdvisorScreen(parent));
    }
}
