package jadx.api.plugins.input.data;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import jadx.api.plugins.input.data.attributes.IJadxAttribute;

public interface IClassData {
	IClassData copy();

	String getInputFileName();

	String getType();

	int getAccessFlags();

	int getInputFileOffset();

	@Nullable
	String getSuperType();

	List<String> getInterfacesTypes();

	void visitFieldsAndMethods(ISeqConsumer<IFieldData> fieldsConsumer, ISeqConsumer<IMethodData> mthConsumer);

	List<IJadxAttribute> getAttributes();

	String getDisassembledCode();

	/**
	 * Optional input class format version string (e.g. "Java 8 (52.0)").
	 */
	default @Nullable String getClassVersion() {
		return null;
	}
}
