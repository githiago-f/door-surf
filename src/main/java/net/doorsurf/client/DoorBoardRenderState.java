package net.doorsurf.client;

//? if >=1.21.2 {
/*import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.item.ItemStack;
//? if >=1.21.4
/^import net.minecraft.client.renderer.item.ItemStackRenderState;^/

/^* Dados da prancha copiados da entidade a cada quadro (1.21.2+ renderiza a partir deste "estado"). ^/
public class DoorBoardRenderState extends EntityRenderState {
    public float yRot;
    public float spin;
    public float flip;
    public float kick;
    //? if >=1.21.4 {
    /^public final ItemStackRenderState item = new ItemStackRenderState();
    ^///?} else
    public ItemStack stack = ItemStack.EMPTY;
}
*///?}
