package jadx.core.dex.visitors.finaly;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.trycatch.ExceptionHandler;
import jadx.core.dex.visitors.regions.ProcessTryCatchRegions;
import jadx.core.utils.BlockUtils;

/**
 * Position of blocks relative to the resulting try/catch/finally.
 * All blocks reachable only from the 'try' block will be placed inside it (see
 * {@link ProcessTryCatchRegions}).
 */
public final class TryCodePlacement {
	private final BlockNode topSplitter;
	private final List<ExceptionHandler> handlers;

	public TryCodePlacement(BlockNode topSplitter, List<ExceptionHandler> handlers) {
		this.topSplitter = topSplitter;
		this.handlers = handlers;
	}

	/**
	 * Block is also used by code without this 'try' block
	 */
	public boolean isShared(BlockNode block) {
		return !block.isDominator(topSplitter);
	}

	/**
	 * Check if code from the block will be placed directly after try/catch/finally:
	 * block must be the common and only exit of the 'try' block and an exception handler.
	 */
	public boolean isAfterTry(BlockNode exitBlock) {
		if (!isHandlerPath(exitBlock)) {
			return false;
		}
		boolean exitReached = false;
		Set<BlockNode> visited = new HashSet<>();
		Deque<BlockNode> queue = new ArrayDeque<>(topSplitter.getSuccessors());
		while (!queue.isEmpty()) {
			BlockNode block = queue.remove();
			if (block == exitBlock) {
				exitReached = true;
				continue;
			}
			if (BlockUtils.isExceptionHandlerPath(block) || !visited.add(block)) {
				continue;
			}
			if (block == topSplitter || block.contains(AFlag.MTH_EXIT_BLOCK)) {
				// 'try' is inside a loop or have other exits
				return false;
			}
			if (!block.isEmpty() && isHandlerPath(block)) {
				// other code will be placed between 'try' and this block
				return false;
			}
			queue.addAll(block.getSuccessors());
		}
		return exitReached;
	}

	private boolean isHandlerPath(BlockNode block) {
		return ProcessTryCatchRegions.isHandlerPath(handlers, block);
	}
}
