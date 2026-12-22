package jadx.api.gui.task;

/**
 * Progress and cancellation handle passed to plugin background tasks.
 */
public interface TaskProgress {

	/**
	 * Returns {@code true} if the task was canceled by the user, project close, or future cancellation.
	 */
	boolean isCanceled();

	/**
	 * Update task progress shown in the GUI progress bar.
	 */
	void setProgress(long current, long total);
}
