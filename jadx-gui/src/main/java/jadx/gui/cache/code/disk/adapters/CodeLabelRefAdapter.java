package jadx.gui.cache.code.disk.adapters;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

import jadx.api.metadata.annotations.CodeLabelRef;

public class CodeLabelRefAdapter implements DataAdapter<CodeLabelRef> {

	@Override
	public void write(DataOutput out, CodeLabelRef value) throws IOException {
		out.writeInt(value.getRelativeOffset());
	}

	@Override
	public CodeLabelRef read(DataInput in) throws IOException {
		return new CodeLabelRef(in.readInt());
	}
}
