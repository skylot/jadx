package jadx.api.plugins.input.files;

import org.jetbrains.annotations.Nullable;

/**
 * Directory or archive container node inside an {@link IInputFileTree}.
 */
public interface IInputDir extends IInputNode {
	@Override
	default boolean isDirectory() {
		return true;
	}

	@Override
	default long getSize() {
		return 0;
	}

	@Nullable
	IInputNode getChild(String name);

	void addChild(IInputNode node);

	void replaceChild(String name, IInputNode replacement);

	boolean removeChild(String name);
}
