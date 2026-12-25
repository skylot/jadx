package jadx.gui.events.services;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import javax.swing.ImageIcon;
import javax.swing.JFrame;

import org.junit.jupiter.api.Test;

import jadx.api.gui.tree.ITreeNode;
import jadx.api.metadata.ICodeNodeRef;
import jadx.api.plugins.gui.BatchRenameRequest;
import jadx.api.plugins.gui.BatchRenameResult;
import jadx.api.plugins.gui.JadxGuiContext;
import jadx.api.plugins.gui.JadxGuiSettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RenameServiceBatchTest {

	private static ICodeNodeRef dummyRef(ICodeNodeRef.AnnType type) {
		return new ICodeNodeRef() {
			private int defPos;

			@Override
			public int getDefPosition() {
				return defPos;
			}

			@Override
			public void setDefPosition(int pos) {
				this.defPos = pos;
			}

			@Override
			public AnnType getAnnType() {
				return type;
			}
		};
	}

	@Test
	void requestFactoriesSetResetFlag() {
		ICodeNodeRef node = dummyRef(ICodeNodeRef.AnnType.CLASS);

		BatchRenameRequest rename = BatchRenameRequest.rename(node, "NewName");
		assertThat(rename.getNode()).isSameAs(node);
		assertThat(rename.getNewName()).isEqualTo("NewName");
		assertThat(rename.isReset()).isFalse();

		BatchRenameRequest emptyRename = BatchRenameRequest.rename(node, "");
		assertThat(emptyRename.isReset()).isTrue();

		BatchRenameRequest reset = BatchRenameRequest.reset(node);
		assertThat(reset.getNewName()).isNull();
		assertThat(reset.isReset()).isTrue();
	}

	@Test
	void requestFactoriesRejectNullArguments() {
		ICodeNodeRef node = dummyRef(ICodeNodeRef.AnnType.CLASS);
		assertThatThrownBy(() -> BatchRenameRequest.rename(null, "NewName"))
				.isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> BatchRenameRequest.rename(node, null))
				.isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> BatchRenameRequest.reset(null))
				.isInstanceOf(NullPointerException.class);
	}

	@Test
	void resultExposesAppliedCountAndUnmodifiableFailures() {
		ICodeNodeRef node = dummyRef(ICodeNodeRef.AnnType.METHOD);
		BatchRenameResult.Failure failure = new BatchRenameResult.Failure(node, "foo", "Failed to resolve");
		BatchRenameResult result = new BatchRenameResult(3, Collections.singletonList(failure));

		assertThat(result.getAppliedCount()).isEqualTo(3);
		assertThat(result.hasFailures()).isTrue();
		assertThat(result.getFailures()).containsExactly(failure);
		assertThat(failure.getNode()).isSameAs(node);
		assertThat(failure.getNewName()).isEqualTo("foo");
		assertThat(failure.getReason()).isEqualTo("Failed to resolve");
		assertThatThrownBy(() -> result.getFailures().add(failure))
				.isInstanceOf(UnsupportedOperationException.class);

		BatchRenameResult ok = new BatchRenameResult(1, Collections.emptyList());
		assertThat(ok.hasFailures()).isFalse();
	}

	@Test
	void defaultGuiContextRejectsBatchRename() {
		JadxGuiContext ctx = new JadxGuiContext() {
			@Override
			public void uiRun(Runnable runnable) {
			}

			@Override
			public void addMenuAction(String name, Runnable action) {
			}

			@Override
			public void addPopupMenuAction(String name, Function<ICodeNodeRef, Boolean> enabled,
					String keyBinding, Consumer<ICodeNodeRef> action) {
			}

			@Override
			public void addTreePopupMenuEntry(String name, Predicate<ITreeNode> addPredicate, Consumer<ITreeNode> action) {
			}

			@Override
			public boolean registerGlobalKeyBinding(String id, String keyBinding, Runnable action) {
				return false;
			}

			@Override
			public void copyToClipboard(String str) {
			}

			@Override
			public JadxGuiSettings settings() {
				return null;
			}

			@Override
			public JFrame getMainFrame() {
				return null;
			}

			@Override
			public ImageIcon getSVGIcon(String name) {
				return null;
			}

			@Override
			public ICodeNodeRef getNodeUnderCaret() {
				return null;
			}

			@Override
			public ICodeNodeRef getNodeUnderMouse() {
				return null;
			}

			@Override
			public ICodeNodeRef getEnclosingNodeUnderCaret() {
				return null;
			}

			@Override
			public ICodeNodeRef getEnclosingNodeUnderMouse() {
				return null;
			}

			@Override
			public boolean open(ICodeNodeRef ref) {
				return false;
			}

			@Override
			public void openUsageDialog(ICodeNodeRef ref) {
			}

			@Override
			public void reloadActiveTab() {
			}

			@Override
			public void reloadAllTabs() {
			}

			@Override
			public void applyNodeRename(ICodeNodeRef node) {
			}
		};

		CompletableFuture<BatchRenameResult> future = ctx.applyNodeRenames(List.of());
		assertThat(future).isCompletedExceptionally();
		assertThatThrownBy(future::get)
				.isInstanceOf(ExecutionException.class)
				.hasCauseInstanceOf(UnsupportedOperationException.class);
	}
}
