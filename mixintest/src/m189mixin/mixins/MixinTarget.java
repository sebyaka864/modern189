package m189mixin.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import m189mixin.Target;

@Mixin(Target.class)
public class MixinTarget {
    @Inject(method = "hello", at = @At("HEAD"), cancellable = true)
    private void m189$hello(CallbackInfoReturnable<String> cir) {
        // A JDK class inside a mixin makes Mixin read it (Java 25 bytes for its Java 8 ASM).
        cir.setReturnValue(Thread.currentThread() != null ? "mixin" : "no thread");
    }
}
