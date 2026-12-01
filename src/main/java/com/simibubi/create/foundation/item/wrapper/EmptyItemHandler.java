package com.simibubi.create.foundation.item.wrapper;

import com.simibubi.create.foundation.item.ItemStackHandler;

public final class EmptyItemHandler extends ItemStackHandler {
	public static final EmptyItemHandler INSTANCE = new EmptyItemHandler();

	private EmptyItemHandler() {
		super(0);
	}
}
