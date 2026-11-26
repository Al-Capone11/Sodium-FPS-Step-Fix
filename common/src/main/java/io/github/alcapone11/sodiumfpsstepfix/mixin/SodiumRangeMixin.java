package io.github.alcapone11.sodiumfpsstepfix.mixin;

import net.caffeinemc.mods.sodium.api.config.option.Range;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fuerza el paso (step) del rango 10-260 de Sodium a 1, es decir, el slider de
 * "Framerate Limit" de las opciones de video de Sodium.
 *
 * POR QUE AQUI Y NO EN SodiumConfigBuilder (mismo cambio aplicado antes en 26.3
 * y 26.2): el mixin anterior (SodiumConfigBuilderMixin) se anclaba al metodo
 * privado SodiumConfigBuilder#buildGeneralPage y redirigia su llamada a
 * IntegerOptionBuilder#setRange(10, 260, 10). Eso dejo de ser valido cuando
 * Sodium cambio esa firma a buildGeneralPage(ConfigBuilder, VanillaOptions) y
 * empezo a derivar min/max/step del OptionInstance vanilla: el selector de
 * metodo deja de resolver y, con "defaultRequire": 1 en el mixins.json, el juego
 * muere al arrancar con InvalidInjectionException. En la linea 26.1.2 ese cambio
 * llego con Sodium 0.9.4-beta.1.
 *
 * En cambio, net.caffeinemc.mods.sodium.api.config.option.Range es API publica y
 * conserva la misma forma en TODAS las Sodium de esta linea (verificado con
 * javap sobre los jars reales):
 *
 *   - mc26.1.2-0.9.1-fabric
 *   - mc26.1.2-0.9.2-fabric / -neoforge (pin de compilacion de esta rama)
 *   - mc26.1.2-0.9.4-beta.1-fabric / -neoforge
 *
 *     -> record Range(int min, int max, int step) con min()/max()/step()
 *
 * y SliderControl$SliderControlElement lee la granularidad del slider con
 * IntegerOption#getSteppedValidator().step(), asi que devolver 1 aqui basta para
 * que el slider permita cualquier FPS (144 incluido):
 *
 *   0.9.1 / 0.9.2: buildGeneralPage -> setRange(10, 260, 10)
 *                  -> IntegerOptionBuilderImpl.setRange(int,int,int)
 *                  -> new Range(10, 260, 10)   <- este mixin lo deja en 1
 *   0.9.4-beta.1:  VanillaOptions -> VanillaOption#getRangeFor
 *                  -> new Range(10, 260, step del OptionInstance)
 *                  (con OptionsMixin esa step ya es 1; devolver 1 es idempotente)
 *
 * El guard (min == 10 && max == 260) es quirurgico: solo el rango del limite de
 * FPS tiene esos limites, el resto de opciones pasa intacto.
 *
 * No se usa @Redirect/@At INVOKE ni el nombre de ningun metodo interno de Sodium:
 * se injecta en el accessor step() del propio record, de modo que el mixin no
 * puede quedar huerfano si Sodium reorganiza sus paginas de configuracion.
 */
@Mixin(Range.class)
public abstract class SodiumRangeMixin {

    @Shadow
    public abstract int min();

    @Shadow
    public abstract int max();

    @Inject(method = "step()I", at = @At("HEAD"), cancellable = true)
    private void sodiumFpsStepFix$forceStepOne(CallbackInfoReturnable<Integer> cir) {
        if (this.min() == 10 && this.max() == 260) {
            // Range del limite de FPS: permitir cualquier valor (paso 1).
            cir.setReturnValue(1);
        }
    }
}
