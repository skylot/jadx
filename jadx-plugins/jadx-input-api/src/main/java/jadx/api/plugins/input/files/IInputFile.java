package jadx.api.plugins.input.files;

import java.io.IOException;
import java.io.InputStream;

/**
 * Lazy file entry inside an {@link IInputFileTree}. Content is only opened/decompressed when
 * {@link #openStream()} or {@link #readBytes()} is called.
 */
public interface IInputFile extends IInputNode {
	@Override
	default boolean isDirectory() {
		return false;
	}

	InputStream openStream() throws IOException;

	default byte[] readBytes() throws IOException {
		try (InputStream in = openStream()) {
			return in.readAllBytes();
		}
	}
}
