package filmcamera.test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;

/** The shared server gametests, as test functions any loader can register. */
public final class ModGameTests {
	public static final String NAMESPACE = "filmcamera-test";

	public static final List<Class<?>> CLASSES = List.of(
		SmokeGameTest.class,
		ItemsGameTest.class,
		ShotGameTest.class,
		DevelopGameTest.class,
		PrintGameTest.class,
		PhotoCleanupGameTest.class,
		AlbumGameTest.class,
		FlashGameTest.class,
		TripodGameTest.class,
		WatchedShotGameTest.class,
		WatchedLootGameTest.class,
		WatchedCommandsGameTest.class,
		WatchedWindowGameTest.class);

	private ModGameTests() {
	}

	/** One function per {@link ModGameTest} method, keyed {@code filmcamera-test:<class_snake>_<method_snake>}. */
	public static Map<Identifier, Consumer<GameTestHelper>> functions() {
		Map<Identifier, Consumer<GameTestHelper>> functions = new LinkedHashMap<>();
		for (Class<?> testClass : CLASSES) {
			for (Method method : testClass.getDeclaredMethods()) {
				if (method.isAnnotationPresent(ModGameTest.class)) {
					check(method);
					functions.put(id(testClass, method), helper -> invoke(testClass, method, helper));
				}
			}
		}
		return functions;
	}

	static Identifier id(Class<?> testClass, Method method) {
		String name = (testClass.getSimpleName() + "_" + method.getName()).replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
		return Identifier.fromNamespaceAndPath(NAMESPACE, name);
	}

	private static void check(Method method) {
		if (method.getParameterCount() != 1 || method.getParameterTypes()[0] != GameTestHelper.class
			|| !Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers()) || method.getReturnType() != void.class) {
			throw new IllegalStateException(method + " must be a public, non-static, void method taking a GameTestHelper");
		}
	}

	private static void invoke(Class<?> testClass, Method method, GameTestHelper helper) {
		try {
			method.invoke(testClass.getDeclaredConstructor().newInstance(), helper);
		} catch (InvocationTargetException e) {
			if (e.getTargetException() instanceof RuntimeException runtime) {
				throw runtime;
			}
			throw new RuntimeException(e.getTargetException());
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException("Couldn't run " + method, e);
		}
	}
}
