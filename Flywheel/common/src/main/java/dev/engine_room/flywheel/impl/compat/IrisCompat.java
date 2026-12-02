package dev.engine_room.flywheel.impl.compat;

import java.lang.reflect.Method;

import org.jetbrains.annotations.Nullable;

import dev.engine_room.flywheel.impl.FlwImpl;

public final class IrisCompat {
	public static final boolean ACTIVE = CompatMod.IRIS.isLoaded;
	@Nullable
	private static final Api API = ACTIVE ? loadApi() : null;

	private IrisCompat() {
	}

	public static boolean isShaderPackInUse() {
		return ACTIVE && (API == null || API.query(API.shaderPackInUse(), true));
	}

	public static boolean isRenderingShadowPass() {
		return API != null && API.query(API.renderingShadowPass(), false);
	}

	@Nullable
	private static Api loadApi() {
		try {
			// Iris is optional. Bind to its public API only when the mod is present.
			Class<?> irisApi = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			return new Api(irisApi.getMethod("getInstance").invoke(null),
				irisApi.getMethod("isShaderPackInUse"), irisApi.getMethod("isRenderingShadowPass"));
		} catch (ReflectiveOperationException | LinkageError e) {
			FlwImpl.LOGGER.warn("Could not access the Iris API. Using vanilla renderers while Iris is installed.", e);
			return null;
		}
	}

	private record Api(Object instance, Method shaderPackInUse, Method renderingShadowPass) {
		boolean query(Method method, boolean fallback) {
			try {
				return (boolean) method.invoke(instance);
			} catch (ReflectiveOperationException | LinkageError e) {
				return fallback;
			}
		}
	}
}
