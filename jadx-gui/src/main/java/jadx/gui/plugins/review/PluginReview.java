package jadx.gui.plugins.review;

import java.nio.file.Path;

import org.jetbrains.annotations.Nullable;

/**
 * Downloaded plugin version opened for review, can be installed after review
 */
public final class PluginReview {
	private final Path file;
	private final String locationId;
	private final @Nullable String version;
	private final String title;

	public PluginReview(Path file, String locationId, @Nullable String version, String title) {
		this.file = file;
		this.locationId = locationId;
		this.version = version;
		this.title = title;
	}

	public Path getFile() {
		return file;
	}

	public String getLocationId() {
		return locationId;
	}

	public @Nullable String getVersion() {
		return version;
	}

	public String getTitle() {
		return title;
	}
}
