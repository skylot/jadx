package jadx.gui.plugins.apiscan;

import java.util.List;

import org.jetbrains.annotations.Nullable;

/**
 * Code which java can load with plugin, but it is not shown and not scanned
 */
public class HiddenCode {

	public enum CheckStatus {
		FULL,
		DX_ENABLED,
		JAVA_INPUT_DISABLED,
		NOT_LOADED
	}

	private final List<String> files;
	private final CheckStatus status;
	private final @Nullable String error;

	HiddenCode(List<String> files, CheckStatus status, @Nullable String error) {
		this.files = files;
		this.status = status;
		this.error = error;
	}

	public List<String> getFiles() {
		return files;
	}

	public CheckStatus getStatus() {
		return status;
	}

	/**
	 * Set if check was stopped by error, files found before it are kept
	 */
	public @Nullable String getError() {
		return error;
	}
}
