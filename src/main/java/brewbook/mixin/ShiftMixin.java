package brewbook.mixin;

import brewbook.Layout;
import brewbook.Stations;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class ShiftMixin {
    @Inject(method = "init", at = @At("HEAD"))
    private void brewbook$shift(CallbackInfo info) {
        Screen screen = (Screen) (Object) this;
        if (Stations.of(screen) != null) Layout.shift(screen);
    }
}
