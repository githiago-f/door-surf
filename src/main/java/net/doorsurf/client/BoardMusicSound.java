package net.doorsurf.client;

import net.doorsurf.DoorSurf;
import net.doorsurf.entity.DoorBoardEntity;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/**
 * Música da prancha: toca "na cabeça" do jogador (sem posição), usa o volume de Música,
 * entra com fade-in e sai com fade-out quando o jogador desce ou desliga a música.
 */
public class BoardMusicSound extends AbstractTickableSoundInstance {
    private static final float FADE_PER_TICK = 0.05f; // ~1 segundo
    private final LocalPlayer player;
    private boolean fadingOut = false;

    public BoardMusicSound(LocalPlayer player) {
        super(DoorSurf.DOOR_RIDE_MUSIC, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
        this.player = player;
        this.looping = false;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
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
    public boolean canStartSilent() {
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
                this.stop();
            }
        } else if (this.volume < 1.0f) {
            this.volume = Math.min(1.0f, this.volume + FADE_PER_TICK);
        }
    }
}
