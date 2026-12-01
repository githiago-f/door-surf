package net.doorsurf.client;

import net.doorsurf.DoorSurf;
import net.doorsurf.entity.DoorBoardEntity;
import net.doorsurf.network.BreakBoardPayload;
import net.doorsurf.network.TrickStatePayload;
import net.doorsurf.network.WipeoutPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class DoorSurfClient implements ClientModInitializer {
    private static boolean wasRiding = false;
    /** Perspectiva anterior, só guardada se o mod mudou a câmera. */
    private static Perspective previousPerspective = null;

    private static KeyBinding toggleMusicKey;
    private static KeyBinding kickflipKey;
    private static boolean musicEnabled = true;
    private static BoardMusicSound music = null;

    private static TrickStatePayload lastSent = null;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(DoorSurf.DOOR_BOARD, DoorBoardRenderer::new);
        toggleMusicKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.doorsurf.toggle_music", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.doorsurf"));
        kickflipKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.doorsurf.kickflip", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.doorsurf"));
        ClientTickEvents.END_CLIENT_TICK.register(DoorSurfClient::onClientTick);
        HudRenderCallback.EVENT.register(TrickHud::render);
    }

    private static void onClientTick(MinecraftClient client) {
        DoorBoardEntity board = client.player != null && client.player.getVehicle() instanceof DoorBoardEntity b ? b : null;
        boolean riding = board != null;

        while (toggleMusicKey.wasPressed()) {
            musicEnabled = !musicEnabled;
            if (client.player != null) {
                client.player.sendMessage(Text.translatable(
                        musicEnabled ? "message.doorsurf.music_on" : "message.doorsurf.music_off"), true);
            }
        }

        boolean kickPressed = false;
        while (kickflipKey.wasPressed()) {
            kickPressed = true;
        }

        if (riding) {
            // Correr (Ctrl ou W duplo): turbo na água, grab no ar
            board.setBoosting(client.options.sprintKey.isPressed() || client.player.isSprinting());
            board.setJumpHeld(client.options.jumpKey.isPressed());
            if (kickPressed) {
                board.queueKickflip();
            }

            Text msg = board.pollMessage();
            if (msg != null) {
                client.player.sendMessage(msg, true);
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
     * Ao subir na prancha, troca para 3ª pessoa (THIRD_PERSON_BACK — a mesma usada por mods
     * de câmera sobre o ombro). Ao descer, volta para a câmera que o jogador usava antes.
     */
    private static void updateCamera(MinecraftClient client, boolean riding) {
        if (riding && !wasRiding) {
            Perspective current = client.options.getPerspective();
            if (current.isFirstPerson()) {
                previousPerspective = current;
                client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }
        } else if (!riding && wasRiding) {
            if (previousPerspective != null) {
                client.options.setPerspective(previousPerspective);
                previousPerspective = null;
            }
        }
    }

    /** Toca a música em loop enquanto estiver na prancha; a música normal do jogo fica pausada. */
    private static void updateMusic(MinecraftClient client, boolean riding) {
        boolean playing = music != null && client.getSoundManager().isPlaying(music);
        if (music != null && !playing) {
            music = null; // terminou (fim da faixa ou fade-out concluído)
        }

        boolean want = riding && musicEnabled;
        if (want) {
            client.getMusicTracker().stop();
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
