package jadx.api.gui;

/**
 * Policy for handling unsaved project changes when opening another project or closing the current
 * project via {@link IMainWindow}.
 */
public enum UnsavedChangesPolicy {
	/**
	 * Fail the returned future without modifying the current project.
	 */
	FAIL,
	/**
	 * Save the current project to its existing file before proceeding. Fails if no project file is
	 * selected.
	 */
	SAVE,
	/**
	 * Discard unsaved changes and proceed without prompting.
	 */
	DISCARD
}
