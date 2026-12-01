package com.simibubi.create.infrastructure.gametest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface GameTest {
	String template();
	int timeoutTicks() default 100;
	int setupTicks() default 0;
	int rotationSteps() default 0;
	boolean required() default true;
	int attempts() default 1;
	int requiredSuccesses() default 1;
}
