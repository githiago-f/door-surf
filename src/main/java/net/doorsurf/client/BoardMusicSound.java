package net.doorsurf.client;

import net.doorsurf.DoorSurf;
import net.doorsurf.entity.DoorBoardEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;

/**
 * Música da prancha: toca "na cabeça" do jogador (sem posição), usa o volume de Música,
 * entra com fade-in e sai com fade-out quando o jogador desce ou desliga a música.
 */
public class BoardMusicSound extends MovingSoundInstance {
    private static final float FADE_PER_TICK = 0.05f; // ~1 segundo
    private final ClientPlayerEntity player;
    private boolean fadingOut = false;

    public BoardMusicSound(ClientPlayerEntity player) {
        super(DoorSurf.DOOR_RIDE_MUSIC, SoundCategory.MUSIC, SoundInstance.createRandom());
        this.player = player;
        this.repeat = false;
        this.relative = true;
        this.attenuationType = SoundInstance.AttenuationType.NONE;
        this.x = 0;
        this.y = 0;
        this.z = 0;
        this.volume = 0.01f;
    }

    public void fadeOut() {
        this.fadingOut = true;
    }

    public boolean isFadingOut() {
        return this.fadingOut;
    }

    @Override
    public boolean shouldAlwaysPlay() {
        return true;
    }

    @Override
    public void tick() {
        if (this.player.isRemoved() || !(this.player.getVehicle() instanceof DoorBoardEntity)) {
            this.fadingOut = true;
        }
        if (this.fadingOut) {
            this.volume -= FADE_PER_TICK;
            if (this.volume <= 0.0f) {
                this.volume = 0.0f;
                this.setDone();
            }
        } else if (this.volume < 1.0f) {
            this.volume = Math.min(1.0f, this.volume + FADE_PER_TICK);
        }
    }
}
