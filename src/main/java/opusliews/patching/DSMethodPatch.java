package opusliews.patching;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Same contract as Necesse's {@code @ModMethodPatch}, but applied by {@link PatchInstaller}
 * instead of the game's mod loader. See {@link PatchInstaller} for why.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface DSMethodPatch {
	Class<?> target();

	String name();

	Class<?>[] arguments();

	int priority() default 0;
}
