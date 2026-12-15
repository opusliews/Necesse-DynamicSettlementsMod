package opusliews.patching;

import necesse.engine.GameLog;
import net.bytebuddy.ByteBuddy;
import net.bytebuddy.agent.ByteBuddyAgent;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.dynamic.ClassFileLocator;
import net.bytebuddy.dynamic.DynamicType;
import net.bytebuddy.implementation.Implementation;
import net.bytebuddy.matcher.ElementMatcher;
import net.bytebuddy.matcher.ElementMatchers;
import net.bytebuddy.utility.JavaModule;

import java.io.File;
import java.lang.instrument.Instrumentation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Applies every {@link DSMethodPatch} and {@link DSConstructorPatch} in this mod with a single
 * class file transformer and a single retransformation pass.
 * <p>
 * Necesse's own loader installs one permanent transformer per patch and, after each one, retransforms
 * every patch class of the mod again. Its cost grows with the square of the patch count: with this
 * mod's ~440 patches it took ~80 seconds and ~560 garbage collections before the main menu, which
 * crashed launches on machines with little free memory.
 * <p>
 * Behaviour is kept identical to Necesse's loader: the same ByteBuddy settings and method matchers,
 * and the same ordering (by priority, then by jar entry order), so the patched bytecode is the same.
 * The one addition is that patches can also target lambda bodies ({@code lambda$...}), which Necesse's cannot.
 * It runs from {@code initSettings()}, which Necesse calls after loading mod classes and before it
 * would apply patches itself, so no game code runs in between.
 */
public final class PatchInstaller {
	private static final String modID = "opusliews.dynamicsettlements";
	private static boolean installed;

	private PatchInstaller() {
	}

	public static synchronized void install() {
		if (installed) return;
		installed = true;

		long startNanos = System.nanoTime();
		List<Patch> patches = discoverPatches();

		// Patches grouped by target class, keeping the global order inside each group.
		Map<String, List<Patch>> patchesByTarget = new LinkedHashMap<>();
		Map<String, Class<?>> targetClasses = new LinkedHashMap<>();
		for (Patch patch : patches) {
			patchesByTarget.computeIfAbsent(patch.target.getName(), key -> new ArrayList<>()).add(patch);
			targetClasses.put(patch.target.getName(), patch.target);
		}

		Map<String, Throwable> failedTypes = new ConcurrentHashMap<>();
		Instrumentation instrumentation = ByteBuddyAgent.install();

		new AgentBuilder.Default(newByteBuddy())
				.disableClassFormatChanges()
				.with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
				.with(AgentBuilder.RedefinitionStrategy.Listener.ErrorEscalating.FAIL_LAST)
				.with(new AgentBuilder.Listener.Adapter() {
					@Override
					public void onError(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded, Throwable throwable) {
						failedTypes.put(typeName, throwable);
					}
				})
				.type(ElementMatchers.anyOf(targetClasses.values().toArray(new Class<?>[0])))
				.transform((builder, type, classLoader, module) -> applyPatches(builder, patchesByTarget.get(type.getName())))
				.installOn(instrumentation);

		if (!failedTypes.isEmpty()) {
			// Necesse's loader skips a patch that fails to build and keeps the others for that class.
			// Do the same: find the failing patches, disable them, and retransform those classes again.
			List<Class<?>> retry = new ArrayList<>();
			for (Map.Entry<String, Throwable> failed : failedTypes.entrySet()) {
				List<Patch> classPatches = patchesByTarget.get(failed.getKey());
				if (classPatches == null) {
					throw new IllegalStateException(modID + " failed to transform " + failed.getKey(), failed.getValue());
				}
				isolateFailingPatches(targetClasses.get(failed.getKey()), classPatches);
				retry.add(targetClasses.get(failed.getKey()));
			}
			failedTypes.clear();
			try {
				instrumentation.retransformClasses(retry.toArray(new Class<?>[0]));
			} catch (Exception e) {
				throw new IllegalStateException(modID + " failed to retransform " + retry, e);
			}
			if (!failedTypes.isEmpty()) {
				Map.Entry<String, Throwable> failed = failedTypes.entrySet().iterator().next();
				throw new IllegalStateException(modID + " failed to transform " + failed.getKey(), failed.getValue());
			}
		}

		for (Patch patch : patches) {
			if (patch.failure != null) {
				GameLog.warn.println(modID + " advice class \"" + patch.adviceClass.getName() + "\" could not be applied to "
						+ patch.target.getName() + patch.callName + " and was skipped: " + patch.failure.getMessage());
			} else if (patch.matched) {
				System.out.println(modID + " transformed " + patch.target.getName() + patch.callName);
			} else {
				GameLog.warn.println(modID + " advice class \"" + patch.adviceClass.getName()
						+ "\" did not complete any patches. Are you sure you're targeting the right class and method?");
			}
		}

		long millis = (System.nanoTime() - startNanos) / 1_000_000L;
		System.out.println(modID + " applied " + patches.size() + " patches to " + targetClasses.size() + " classes in " + millis + " ms");
	}

	/**
	 * ByteBuddy ignores compiler-generated methods by default, which hides lambda bodies from patches.
	 * They are made visible here, and {@link Patch#matcher()} only lets patches that name a lambda match them.
	 */
	private static ByteBuddy newByteBuddy() {
		return new ByteBuddy().ignore(ElementMatchers.none());
	}

	private static DynamicType.Builder<?> applyPatches(DynamicType.Builder<?> builder, List<Patch> patches) {
		if (patches == null) return builder;
		// Necesse applies one patch per pass, so the last patch ends up outermost (its enter code runs
		// first). Within a single builder the first visitor added is outermost, so add them in reverse.
		for (int i = patches.size() - 1; i >= 0; i--) {
			Patch patch = patches.get(i);
			if (patch.failure != null) continue;
			builder = builder.visit(Advice.to(patch.adviceClass).on(patch.matcher()));
		}
		return builder;
	}

	/**
	 * Only runs when a class failed to transform. Builds the class in memory with its patches added one
	 * at a time, in order, and marks each patch that makes the build fail, matching how Necesse's
	 * one-transformer-per-patch loader ends up skipping exactly those patches.
	 */
	private static void isolateFailingPatches(Class<?> target, List<Patch> patches) {
		ClassFileLocator locator = ClassFileLocator.ForClassLoader.of(target.getClassLoader());
		List<Patch> working = new ArrayList<>();
		for (Patch patch : patches) {
			working.add(patch);
			try {
				DynamicType.Builder<?> builder = newByteBuddy()
						.with(Implementation.Context.Disabled.Factory.INSTANCE)
						.redefine(target, locator);
				builder = applyPatches(builder, working);
				builder.make();
			} catch (RuntimeException | LinkageError e) {
				working.remove(working.size() - 1);
				patch.failure = e;
			}
		}
	}

	/**
	 * Finds patch classes in the same order Necesse's loader would: jar entry order, then a stable
	 * sort by priority (Necesse inserts equal priorities after existing ones, which a stable sort matches).
	 */
	private static List<Patch> discoverPatches() {
		List<Patch> patches = new ArrayList<>();
		ClassLoader classLoader = PatchInstaller.class.getClassLoader();

		File jarLocation;
		try {
			jarLocation = new File(PatchInstaller.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		} catch (Exception e) {
			throw new IllegalStateException(modID + " could not locate its own jar to find patches", e);
		}

		try (JarFile jar = new JarFile(jarLocation)) {
			Enumeration<JarEntry> entries = jar.entries();
			while (entries.hasMoreElements()) {
				JarEntry entry = entries.nextElement();
				String name = entry.getName();
				if (entry.isDirectory() || !name.endsWith(".class")) continue;
				if (!name.startsWith("opusliews/") && !name.startsWith("necesse/")) continue;

				String className = name.substring(0, name.length() - ".class".length()).replace('/', '.');
				Class<?> adviceClass = Class.forName(className, false, classLoader);

				DSMethodPatch methodPatch = adviceClass.getAnnotation(DSMethodPatch.class);
				if (methodPatch != null) {
					patches.add(new Patch(adviceClass, methodPatch.target(), methodPatch.name(), methodPatch.arguments(), methodPatch.priority()));
					continue;
				}

				DSConstructorPatch constructorPatch = adviceClass.getAnnotation(DSConstructorPatch.class);
				if (constructorPatch != null) {
					patches.add(new Patch(adviceClass, constructorPatch.target(), null, constructorPatch.arguments(), constructorPatch.priority()));
				}
			}
		} catch (Exception e) {
			throw new IllegalStateException(modID + " could not read its patch classes from " + jarLocation, e);
		}

		patches.sort(Comparator.comparingInt(patch -> patch.priority));
		return patches;
	}

	private static final class Patch {
		private final Class<?> adviceClass;
		private final Class<?> target;
		private final String methodName; // null for constructor patches
		private final Class<?>[] arguments;
		private final int priority;
		private final String callName;
		private volatile boolean matched;
		private volatile Throwable failure;

		private Patch(Class<?> adviceClass, Class<?> target, String methodName, Class<?>[] arguments, int priority) {
			this.adviceClass = adviceClass;
			this.target = target;
			this.methodName = methodName;
			this.arguments = arguments;
			this.priority = priority;

			StringBuilder call = new StringBuilder(".").append(methodName == null ? "<constructor>" : methodName).append('(');
			for (int i = 0; i < arguments.length; i++) {
				if (i > 0) call.append(", ");
				call.append(arguments[i].getSimpleName());
			}
			this.callName = call.append(')').toString();
		}

		/** The same matcher Necesse builds, plus lambda support, wrapped to record whether it matched anything. */
		private ElementMatcher<MethodDescription> matcher() {
			boolean targetsLambda = methodName != null && methodName.startsWith("lambda$");
			ElementMatcher<? super MethodDescription> base = methodName == null
					? ElementMatchers.isConstructor().and(ElementMatchers.takesArguments(arguments))
					: ElementMatchers.isMethod().and(ElementMatchers.named(methodName)).and(ElementMatchers.takesArguments(arguments));

			return new ElementMatcher.Junction.AbstractBase<MethodDescription>() {
				@Override
				public boolean matches(MethodDescription target) {
					boolean matches = (targetsLambda || !target.isSynthetic()) && base.matches(target);
					if (matches) matched = true;
					return matches;
				}
			};
		}
	}
}
