package jadx.gui.jobs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jadx.gui.plugins.context.TestMainWindowShim;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.panel.ProgressPanel;

import static org.assertj.core.api.Assertions.assertThat;

class LoadTaskTest {
	private final List<String> uiData = Collections.synchronizedList(new ArrayList<>());
	private BackgroundExecutor executor;

	@BeforeEach
	void init() {
		MainWindow mainWindow = TestMainWindowShim.build();
		executor = new BackgroundExecutor(mainWindow.getSettings(), new ProgressPanel(mainWindow, false));
	}

	@AfterEach
	void close() {
		executor.cancelAll();
	}

	@Test
	void showLoadedData() throws Exception {
		executor.execute(buildTask(() -> "code"));
		executor.waitForComplete();
		TestMainWindowShim.waitForUiThread();
		assertThat(uiData).containsExactly("code");
	}

	@Test
	void skipCanceledLoad() throws Exception {
		CountDownLatch started = new CountDownLatch(1);
		executor.execute(buildTask(() -> {
			started.countDown();
			try {
				Thread.sleep(60_000);
			} catch (InterruptedException e) {
				throw new IllegalStateException("Load interrupted", e);
			}
			return "code";
		}));
		started.await();
		executor.cancelAll();
		TestMainWindowShim.waitForUiThread();
		assertThat(uiData).isEmpty();
	}

	@Test
	void skipFailedLoad() throws Exception {
		executor.execute(buildTask(() -> {
			throw new IllegalStateException("Load failed");
		}));
		executor.waitForComplete();
		TestMainWindowShim.waitForUiThread();
		assertThat(uiData).isEmpty();
	}

	private LoadTask<String> buildTask(Supplier<String> load) {
		return new LoadTask<>("test", load, uiData::add) {
			@Override
			public int getCancelTimeoutMS() {
				return 0; // interrupt at once
			}
		};
	}
}
