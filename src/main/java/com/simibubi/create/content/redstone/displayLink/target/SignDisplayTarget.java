package com.simibubi.create.content.redstone.displayLink.target;

import java.util.List;

import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;

import net.createmod.catnip.api.data.Couple;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;

public class SignDisplayTarget extends DisplayTarget {

	@Override
	public void acceptText(int line, List<MutableComponent> text, DisplayLinkContext context) {
		BlockEntity be = context.getTargetBlockEntity();
		if (!(be instanceof SignBlockEntity sign))
			return;

		boolean changed = false;
		Couple<SignText> signText = Couple.createWithContext(side -> sign.getText(side ? SignTextSlot.FRONT : SignTextSlot.BACK));
		for (int i = 0; i < text.size() && i + line < 4; i++) {
			if (i == 0)
				reserve(i + line, sign, context);
			if (i > 0 && isReserved(i + line, sign, context))
				break;

			final int iFinal = i;
			String content = text.get(iFinal).getString(sign.getMaxTextLineWidth());
			signText = signText.map(st -> withMessage(st, iFinal + line, Component.literal(content)));
			changed = true;
		}

		if (changed) {
			signText.forEachWithContext((contents, side) -> sign.setText(contents, side ? SignTextSlot.FRONT : SignTextSlot.BACK));
			context.level()
				.sendBlockUpdated(context.getTargetPos(), sign.getBlockState(), sign.getBlockState(), 2);
		}
	}

	@Override
	public DisplayTargetStats provideStats(DisplayLinkContext context) {
		return new DisplayTargetStats(4, 15, this);
	}

	@Override
	public boolean requiresComponentSanitization() {
		return true;
	}

	private static SignText withMessage(SignText text, int line, Component message) {
		var messages = new java.util.ArrayList<>(text.getMessages(false));
		var filtered = new java.util.ArrayList<>(text.getMessages(true));
		messages.set(line, message);
		filtered.set(line, message);
		return new SignText(messages, filtered, text.getColor(), text.hasGlowingText());
	}
}
