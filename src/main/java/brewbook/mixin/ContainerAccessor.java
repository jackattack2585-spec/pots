package brewbook.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface ContainerAccessor {
    @Accessor("leftPos") int brewbook$getLeftPos();
    @Mutable @Accessor("leftPos") void brewbook$setLeftPos(int leftPos);
    @Invoker("updateSlotWidgets") void brewbook$updateSlotWidgets();
}
