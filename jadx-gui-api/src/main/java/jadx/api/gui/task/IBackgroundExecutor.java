package jadx.api.gui.task;

import java.util.List;
import java.util.function.Consumer;

/**
 * Background task executor.
 * Progress bar will appear to show task running progress.
 */
public interface IBackgroundExecutor {

	/**
	 * Execute runnable in background
	 */
	void execute(String title, Runnable backgroundRunnable);

	/**
	 * Execute single runnable in background,
	 * and after it finished, run {@code onFinishUiRunnable} in UI thread.
	 */
	void execute(String title, Runnable backgroundRunnable, Consumer<TaskStatus> onFinishUiRunnable);

	/**
	 * Execute several background jobs in parallel with an additional job on finish
	 */
	void execute(String title, List<Runnable> backgroundJobs, Consumer<TaskStatus> onFinishUiRunnable);

	/**
	 * Execute custom task, check {@link IBackgroundTask}
	 */
	void execute(IBackgroundTask task);
}
