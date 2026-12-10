package com.simibubi.create.compat.connected.bootstrap;

import java.util.Map;
import java.util.Set;

import net.neoforged.neoforgespi.transformation.ClassProcessor;
import net.neoforged.neoforgespi.transformation.ClassProcessorIds;
import net.neoforged.neoforgespi.transformation.ProcessorName;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.ClassNode;

/** Links Connected to this fork's Flywheel, item placement, and transfer APIs. */
public final class ConnectedApiProcessor implements ClassProcessor {

	@Override
	public ProcessorName name() {
		return new ProcessorName("create", "connected_api");
	}

	@Override
	public Set<ProcessorName> runsBefore() {
		return Set.of(ClassProcessorIds.MIXIN_FRAME_CONTEXT, ClassProcessorIds.COMPUTING_FRAMES);
	}

	@Override
	public Set<ProcessorName> runsAfter() {
		// The remapper updates the types in existing stack frames, so FML need not recompute them.
		return Set.of();
	}

	@Override
	public boolean handlesClass(SelectionContext context) {
		return !context.empty() && context.type().getInternalName().startsWith("com/hlysine/create_connected/");
	}

	@Override
	public ComputeFlags processClass(TransformationContext context) {
		ClassNode original = context.node();
		ClassNode remapped = new ClassNode(Opcodes.ASM9);
		ConnectedRemapper remapper = new ConnectedRemapper();
		original.accept(new ClassRemapper(remapped, remapper));
		if (!remapper.changed)
			return ComputeFlags.NO_REWRITE;

		// FML owns the original node. Replace the parts that can contain type references.
		original.signature = remapped.signature;
		original.superName = remapped.superName;
		original.interfaces = remapped.interfaces;
		original.outerClass = remapped.outerClass;
		original.outerMethodDesc = remapped.outerMethodDesc;
		original.visibleAnnotations = remapped.visibleAnnotations;
		original.invisibleAnnotations = remapped.invisibleAnnotations;
		original.visibleTypeAnnotations = remapped.visibleTypeAnnotations;
		original.invisibleTypeAnnotations = remapped.invisibleTypeAnnotations;
		original.innerClasses = remapped.innerClasses;
		original.nestHostClass = remapped.nestHostClass;
		original.nestMembers = remapped.nestMembers;
		original.permittedSubclasses = remapped.permittedSubclasses;
		original.recordComponents = remapped.recordComponents;
		original.fields = remapped.fields;
		original.methods = remapped.methods;
		context.audit("Linked Create: Connected to this Create fork's API");
		return ComputeFlags.SIMPLE_REWRITE;
	}

	private static final class ConnectedRemapper extends Remapper {
		private static final String CONNECTED_FLYWHEEL = "dev/engine_room/create_flywheel/";
		private static final String CREATE_FLYWHEEL = "dev/engine_room/flywheel/";
		private static final String CONNECTED_TRANSFER = "com/simibubi/create/compat/neoforge263/";
		private static final String CREATE_FOUNDATION = "com/simibubi/create/foundation/";
		private static final Map<String, String> CREATE_TYPES = Map.of(
			CREATE_FOUNDATION + "item/CustomBlockEntityTagItem", CREATE_FOUNDATION + "item/BlockEntityPlacementItem",
			CONNECTED_TRANSFER + "fluids/capability/IFluidHandler", CREATE_FOUNDATION + "fluid/IFluidHandler",
			CONNECTED_TRANSFER + "fluids/capability/IFluidHandler$FluidAction", CREATE_FOUNDATION + "fluid/IFluidHandler$FluidAction",
			CONNECTED_TRANSFER + "fluids/capability/templates/FluidTank", CREATE_FOUNDATION + "fluid/FluidTank",
			CONNECTED_TRANSFER + "items/IItemHandler", CREATE_FOUNDATION + "item/IItemHandler",
			CONNECTED_TRANSFER + "items/IItemHandlerModifiable", CREATE_FOUNDATION + "item/IItemHandlerModifiable",
			CONNECTED_TRANSFER + "items/ItemStackHandler", CREATE_FOUNDATION + "item/ItemStackHandler",
			CONNECTED_TRANSFER + "items/wrapper/CombinedInvWrapper", CREATE_FOUNDATION + "item/wrapper/CombinedInvWrapper"
		);
		private boolean changed;

		private ConnectedRemapper() {
			super(Opcodes.ASM9);
		}

		@Override
		public String map(String internalName) {
			if (internalName.startsWith(CONNECTED_FLYWHEEL)) {
				changed = true;
				return CREATE_FLYWHEEL + internalName.substring(CONNECTED_FLYWHEEL.length());
			}
			String mapped = CREATE_TYPES.get(internalName);
			if (mapped == null)
				return internalName;
			changed = true;
			return mapped;
		}
	}
}
