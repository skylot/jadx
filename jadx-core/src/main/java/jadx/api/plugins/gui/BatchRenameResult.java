package jadx.api.plugins.gui;

import java.util.Collections;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import jadx.api.metadata.ICodeNodeRef;

/**
 * Result of {@link JadxGuiContext#applyNodeRenames(List)}.
 */
public final class BatchRenameResult {
	private final int appliedCount;
	private final List<Failure> failures;

	public BatchRenameResult(int appliedCount, List<Failure> failures) {
		this.appliedCount = appliedCount;
		this.failures = Collections.unmodifiableList(failures);
	}

	public int getAppliedCount() {
		return appliedCount;
	}

	public List<Failure> getFailures() {
		return failures;
	}

	public boolean hasFailures() {
		return !failures.isEmpty();
	}

	/**
	 * Details for a single rename request that could not be applied.
	 */
	public static final class Failure {
		private final @Nullable ICodeNodeRef node;
		private final @Nullable String newName;
		private final String reason;

		public Failure(@Nullable ICodeNodeRef node, @Nullable String newName, String reason) {
			this.node = node;
			this.newName = newName;
			this.reason = reason;
		}

		public @Nullable ICodeNodeRef getNode() {
			return node;
		}

		public @Nullable String getNewName() {
			return newName;
		}

		public String getReason() {
			return reason;
		}

		@Override
		public String toString() {
			return "Failure{node=" + node + ", newName='" + newName + "', reason='" + reason + "'}";
		}
	}
}
