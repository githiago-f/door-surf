package net.doorsurf.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.doorsurf.DoorSurf;
import net.doorsurf.entity.DoorBoardEntity;
import net.doorsurf.network.BreakBoardPayload;
import net.doorsurf.network.TrickStatePayload;
import net.doorsurf.network.WipeoutPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
//? if <26.1 {
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
//?} else {
/*import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
*///?}
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class DoorSurfClient implements ClientModInitializer {
    private static boolean wasRiding = false;
    /** Câmera anterior, só guardada se o mod mudou a câmera. */
    private static CameraType previousCamera = null;

    private static KeyMapping toggleMusicKey;
    private static KeyMapping kickflipKey;
    private static boolean musicEnabled = true;
    private static BoardMusicSound music = null;

    private static TrickStatePayload lastSent = null;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(DoorSurf.DOOR_BOARD, DoorBoardRenderer::new);
        //? if <1.21.9 {
        String category = "category.doorsurf";
        //?} else
        /*KeyMapping.Category category = KeyMapping.Category.register(DoorSurf.id("main"));*/
        toggleMusicKey = registerKey(
                new KeyMapping("key.doorsurf.toggle_music", InputConstants.KEY_B, category));
        kickflipKey = registerKey(
                new KeyMapping("key.doorsurf.kickflip", InputConstants.KEY_R, category));
        ClientTickEvents.END_CLIENT_TICK.register(DoorSurfClient::onClientTick);
        //? if <26.1 {
        HudRenderCallback.EVENT.register(TrickHud::render);
        //?} else
        /*HudElementRegistry.addLast(DoorSurf.id("tricks"), TrickHud::render);*/
    }

    private static KeyMapping registerKey(KeyMapping key) {
        //? if <26.1 {
        return KeyBindingHelper.registerKeyBinding(key);
        //?} else
        /*return KeyMappingHelper.registerKeyMapping(key);*/
    }

    private static void onClientTick(Minecraft client) {
        DoorBoardEntity board = client.player != null && client.player.getVehicle() instanceof DoorBoardEntity b ? b : null;
        boolean riding = board != null;

        while (toggleMusicKey.consumeClick()) {
            musicEnabled = !musicEnabled;
            if (client.player != null) {
                DoorBoardEntity.showActionBar(client.player, Component.translatable(
                        musicEnabled ? "message.doorsurf.music_on" : "message.doorsurf.music_off"));
            }
        }

        boolean kickPressed = false;
        while (kickflipKey.consumeClick()) {
            kickPressed = true;
        }

        if (riding) {
            // Correr (Ctrl ou W duplo): turbo na água, grab no ar
            board.setBoosting(client.options.keySprint.isDown() || client.player.isSprinting());
            board.setJumpHeld(client.options.keyJump.isDown());
            if (kickPressed) {
                board.queueKickflip();
            }

            Component msg = board.pollMessage();
            if (msg != null) {
                DoorBoardEntity.showActionBar(client.player, msg);
            }
            if (board.pollCrash()) {
                ClientPlayNetworking.send(new BreakBoardPayload(board.getId()));
                lastSent = null;
            } else if (board.pollWipeout()) {
                ClientPlayNetworking.send(new WipeoutPayload(board.getId()));
                lastSent = null;
            } else {
                syncTrickState(board);
            }
        } else {
            lastSent = null;
        }

        updateCamera(client, riding);
        updateMusic(client, riding);
        wasRiding = riding;
    }

    /** Envia os ângulos da manobra para o servidor só quando mudam. */
    private static void syncTrickState(DoorBoardEntity board) {
        TrickStatePayload now = new TrickStatePayload(board.getId(),
                board.getSpin(1f), board.getFlip(1f), board.getKick(1f), board.isGrabbing());
        if (!now.equals(lastSent)) {
            ClientPlayNetworking.send(now);
            lastSent = now;
        }
    }

    /**
     * Ao subir na prancha, troca para 3ª pessoa (a mesma usada por mods de câmera sobre o ombro).
     * Ao descer, volta para a câmera que o jogador usava antes.
     */
    private static void updateCamera(Minecraft client, boolean riding) {
        if (riding && !wasRiding) {
            CameraType current = client.options.getCameraType();
            if (current.isFirstPerson()) {
                previousCamera = current;
                client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        } else if (!riding && wasRiding) {
            if (previousCamera != null) {
                client.options.setCameraType(previousCamera);
                previousCamera = null;
            }
        }
    }

    /** Toca a música em loop enquanto estiver na prancha; a música normal do jogo fica pausada. */
    private static void updateMusic(Minecraft client, boolean riding) {
        boolean playing = music != null && client.getSoundManager().isActive(music);
        if (music != null && !playing) {
            music = null; // terminou (fim da faixa ou fade-out concluído)
        }

        boolean want = riding && musicEnabled;
        if (want) {
            client.getMusicManager().stopPlaying();
            if (music == null || music.isFadingOut()) {
                if (music != null) {
                    client.getSoundManager().stop(music);
                }
                music = new BoardMusicSound(client.player);
                client.getSoundManager().play(music);
            }
        } else if (music != null && !music.isFadingOut()) {
            music.fadeOut();
        }
    }
}
