package net.doorsurf.client;

/**
 * Dados da prancha guardados no "render state" do jogador (1.21.2+), preenchidos pelo
 * LivingEntityRendererMixin e lidos pela pose (HumanoidModelMixin) e pela rotação das manobras.
 */
public interface BoardRiderState {
    boolean doorsurf$onBoard();

    float doorsurf$boardYaw();

    float doorsurf$spin();

    float doorsurf$flip();

    float doorsurf$lean();

    boolean doorsurf$boosting();

    boolean doorsurf$grabbing();

    void doorsurf$set(boolean onBoard, float boardYaw, float spin, float flip, float lean, boolean boosting, boolean grabbing);
}
