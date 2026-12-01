package filmcamera.test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a server gametest that runs on every loader: a public, non-static, void method taking a
 * {@code GameTestHelper}, in one of {@link ModGameTests#CLASSES}. Each runs in an empty 8 x 8 x 8 structure with the
 * default environment and 20 ticks, as Fabric's own {@code @GameTest} gave them. The build writes a test instance for
 * each one (see {@code generateGameTestInstances}); each loader registers {@link ModGameTests#functions()}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface ModGameTest {
}
