package com.simibubi.create.infrastructure.gametest;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Locale;

import com.simibubi.create.Create;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;

record CreateTestFunction(Identifier id, Identifier structure, Method method, GameTest options) {
	static CreateTestFunction from(Method method) {
		GameTest options = method.getAnnotation(GameTest.class);
		GameTestGroup group = method.getDeclaringClass().getAnnotation(GameTestGroup.class);
		if (group == null || !Modifier.isStatic(method.getModifiers()) || method.getReturnType() != void.class
			|| method.getParameterCount() != 1 || method.getParameterTypes()[0] != CreateGameTestHelper.class)
			throw new IllegalArgumentException("Invalid Create GameTest method " + method);

		String methodName = method.getName().replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
		Identifier id = Create.asResource(group.path() + "/" + methodName);
		Identifier structure = Identifier.fromNamespaceAndPath(group.namespace(),
			"gametest/" + group.path() + "/" + options.template());
		return new CreateTestFunction(id, structure, method, options);
	}

	void run(GameTestHelper helper) {
		try {
			method.invoke(null, CreateGameTestHelper.of(helper));
		} catch (InvocationTargetException failure) {
			if (failure.getCause() instanceof RuntimeException exception)
				throw exception;
			throw new IllegalStateException("Create GameTest failed: " + id, failure.getCause());
		} catch (IllegalAccessException failure) {
			throw new IllegalStateException("Cannot run Create GameTest: " + id, failure);
		}
	}
}
