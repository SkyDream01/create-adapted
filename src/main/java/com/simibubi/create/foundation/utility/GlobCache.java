package com.simibubi.create.foundation.utility;

import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;

import net.createmod.catnip.api.data.Glob;

public class GlobCache {
	// Keep the empty regex marker used by destination suggestions to skip invalid filters.
	private static final Pattern INVALID_PATTERN = Pattern.compile("");
	private static final CacheLoader<String, Pattern> LOADER = CacheLoader.from(globPattern -> {
		try {
			return Pattern.compile(Glob.toRegexPattern(globPattern));
		} catch (PatternSyntaxException ignored) {
			return INVALID_PATTERN;
		}
	});
	private static final LoadingCache<String, Pattern> GLOB_CACHE = CacheBuilder.newBuilder()
		.expireAfterAccess(15, TimeUnit.MINUTES)
		.maximumSize(2048)
		.build(LOADER);

	public static Pattern get(String globPattern) {
		return GLOB_CACHE.getUnchecked(globPattern);
	}

	public static Predicate<String> getPredicate(String globPattern) {
		Pattern pattern = get(globPattern);
		return pattern == INVALID_PATTERN ? value -> false : pattern.asMatchPredicate();
	}
}
