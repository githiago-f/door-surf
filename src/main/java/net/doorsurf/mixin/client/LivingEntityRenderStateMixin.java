package net.doorsurf.mixin.client;

//? if >=1.21.2 {
/*import net.doorsurf.client.BoardRiderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/^* Acrescenta os dados da prancha ao render state de qualquer entidade viva (1.21.2+). ^/
@Mixin(LivingEntityRenderState.class)
public abstract class LivingEntityRenderStateMixin implements BoardRiderState {
    @Unique private boolean doorsurf$onBoard;
    @Unique private float doorsurf$boardYaw;
    @Unique private float doorsurf$spin;
    @Unique private float doorsurf$flip;
    @Unique private float doorsurf$lean;
    @Unique private boolean doorsurf$boosting;
    @Unique private boolean doorsurf$grabbing;

    @Override
    public boolean doorsurf$onBoard() {
        return this.doorsurf$onBoard;
    }

    @Override
    public float doorsurf$boardYaw() {
        return this.doorsurf$boardYaw;
    }

    @Override
    public float doorsurf$spin() {
        return this.doorsurf$spin;
    }

    @Override
    public float doorsurf$flip() {
        return this.doorsurf$flip;
    }

    @Override
    public float doorsurf$lean() {
        return this.doorsurf$lean;
    }

    @Override
    public boolean doorsurf$boosting() {
        return this.doorsurf$boosting;
    }

    @Override
    public boolean doorsurf$grabbing() {
        return this.doorsurf$grabbing;
    }

    @Override
    public void doorsurf$set(boolean onBoard, float boardYaw, float spin, float flip, float lean, boolean boosting, boolean grabbing) {
        this.doorsurf$onBoard = onBoard;
        this.doorsurf$boardYaw = boardYaw;
        this.doorsurf$spin = spin;
        this.doorsurf$flip = flip;
        this.doorsurf$lean = lean;
        this.doorsurf$boosting = boosting;
        this.doorsurf$grabbing = grabbing;
    }
}
*///?}
