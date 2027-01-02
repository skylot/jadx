package jadx.core.dex.visitors.finaly;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.LoopInfo;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.trycatch.ExceptionHandler;
import jadx.core.dex.trycatch.TryCatchBlockAttr;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;

/**
 * Compiler adds a copy of the finally body to every way out of the 'try' block.
 * If a copy was not found (or only a part of it), it stays in the 'try' block,
 * so the finally body will be executed twice.
 */
final class TryExitsCheck {

	/**
	 * @param copies finally instructions with found copies
	 */
	static boolean isAllCopiesFound(MethodNode mth, TryCatchBlockAttr tryBlock, ExceptionHandler finallyHandler,
			Map<InsnNode, List<InsnNode>> copies) {
		if (!isBodyFound(finallyHandler.getHandlerBlock(), copies.keySet())) {
			return false;
		}
		TryExitsCheck check = new TryExitsCheck(mth, tryBlock.getTopSplitter(), copies.values());
		check.collectTryBlocks(tryBlock, finallyHandler);
		check.skipAllowed = isBodyCanBeSkipped(finallyHandler.getHandlerBlock(), copies.keySet());
		// code between top splitter and first covered block also will be placed in 'try' block,
		// but a loop around it can be finished there without entering the 'try' block
		List<LoopInfo> outerLoops = mth.getAllLoopsForBlock(tryBlock.getTopSplitter());
		if (check.isExitReachable(check.tryBlocks, Collections.emptyList())) {
			return false;
		}
		check.skipAllowed = false;
		return !check.isExitReachable(tryBlock.getTopSplitter().getCleanSuccessors(), outerLoops);
	}

	private final BlockNode mthExit;
	private final BlockNode topSplitter;
	private final Set<InsnNode> copyInsns = new HashSet<>();
	private final Set<BlockNode> tryBlocks = new LinkedHashSet<>();
	private final Set<BlockNode> visited = new HashSet<>();
	private boolean skipAllowed;

	private TryExitsCheck(MethodNode mth, BlockNode topSplitter, Collection<List<InsnNode>> copies) {
		this.mthExit = mth.getExitBlock();
		this.topSplitter = topSplitter;
		copies.forEach(copyInsns::addAll);
	}

	/**
	 * Check if there is a path to the method exit or to the next iteration of an outer loop
	 * without a found copy of the finally body
	 */
	private boolean isExitReachable(Collection<BlockNode> startBlocks, List<LoopInfo> ignoreExitsFromLoops) {
		Deque<BlockNode> queue = new ArrayDeque<>(startBlocks);
		while (!queue.isEmpty()) {
			BlockNode block = queue.remove();
			if (ListUtils.anyMatch(ignoreExitsFromLoops, loop -> !loop.getLoopBlocks().contains(block))) {
				continue;
			}
			if (block == mthExit || block == topSplitter) {
				return true;
			}
			if (visited.add(block)
					&& !ListUtils.anyMatch(block.getInstructions(), copyInsns::contains)
					&& !isCaughtThrow(block)) {
				// clean successors can't be used here: these don't include start of the loop
				queue.addAll(ListUtils.filter(block.getSuccessors(),
						s -> !s.contains(AType.EXC_HANDLER) && !isBodySkipped(block, s)));
			}
		}
		return false;
	}

	/**
	 * If only the condition of the copy was not found, a jump over this copy is not a missed way out
	 */
	private boolean isBodySkipped(BlockNode ifBlock, BlockNode successor) {
		if (!skipAllowed || !BlockUtils.checkLastInsnType(ifBlock, InsnType.IF)) {
			return false;
		}
		BlockNode next = BlockUtils.followEmptyPath(successor);
		return (next.isReturnBlock() && next.getInstructions().size() == 1)
				|| ListUtils.anyMatch(ifBlock.getCleanSuccessors(), s -> s != successor && BlockUtils.isPathExists(s, next));
	}

	/**
	 * Check if copies were found for every call and assignment of the finally body
	 */
	private static boolean isBodyFound(BlockNode handlerBlock, Set<InsnNode> foundInsns) {
		return !ListUtils.anyMatch(collectBody(handlerBlock, block -> true),
				block -> ListUtils.anyMatch(block.getInstructions(), insn -> isAction(insn) && !foundInsns.contains(insn)));
	}

	/**
	 * Check if a condition in the finally body allows to pass it without any actions,
	 * for example: 'if (stream != null) { stream.close(); }'
	 */
	private static boolean isBodyCanBeSkipped(BlockNode handlerBlock, Set<InsnNode> foundInsns) {
		Set<BlockNode> passed = collectBody(handlerBlock, block -> !ListUtils.anyMatch(block.getInstructions(), foundInsns::contains));
		return ListUtils.anyMatch(passed, block -> BlockUtils.checkLastInsnType(block, InsnType.THROW));
	}

	private static Set<BlockNode> collectBody(BlockNode handlerBlock, Predicate<BlockNode> filter) {
		Set<BlockNode> body = new LinkedHashSet<>();
		Deque<BlockNode> queue = new ArrayDeque<>();
		queue.add(handlerBlock);
		while (!queue.isEmpty()) {
			BlockNode block = queue.remove();
			if (filter.test(block) && body.add(block)) {
				queue.addAll(block.getCleanSuccessors());
			}
		}
		return body;
	}

	private static boolean isAction(InsnNode insn) {
		switch (insn.getType()) {
			case INVOKE:
			case IPUT:
			case SPUT:
			case APUT:
				return true;
			default:
				return false;
		}
	}

	/**
	 * Exceptions from these blocks always go to one of the handlers checked here
	 */
	private boolean isCaughtThrow(BlockNode block) {
		return tryBlocks.contains(block) && BlockUtils.checkLastInsnType(block, InsnType.THROW);
	}

	/**
	 * Collect blocks covered by the 'finally' handler and first blocks of 'catch' clauses
	 */
	private void collectTryBlocks(TryCatchBlockAttr tryBlock, ExceptionHandler finallyHandler) {
		tryBlocks.addAll(tryBlock.getBlocks());
		for (ExceptionHandler handler : tryBlock.getHandlers()) {
			if (handler != finallyHandler) {
				tryBlocks.add(handler.getHandlerBlock());
			}
		}
		for (TryCatchBlockAttr innerTryBlock : tryBlock.getInnerTryBlocks()) {
			collectTryBlocks(innerTryBlock, finallyHandler);
		}
	}
}
