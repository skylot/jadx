package jadx.plugins.input.dex.utils;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.android.tools.smali.baksmali.Adaptors.ClassDefinition;
import com.android.tools.smali.baksmali.BaksmaliOptions;
import com.android.tools.smali.baksmali.formatter.BaksmaliWriter;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedClassDef;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.reference.FieldReference;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;

import jadx.api.plugins.input.data.DisassembledCode;
import jadx.api.plugins.input.data.DisassembledCode.CodeRef;

public class SmaliUtils {
	private static final Logger LOG = LoggerFactory.getLogger(SmaliUtils.class);

	public static String getSmaliCode(byte[] dexBuf, int clsDefOffset) {
		return getAnnotatedSmaliCode(dexBuf, clsDefOffset).getCode();
	}

	public static DisassembledCode getAnnotatedSmaliCode(byte[] dexBuf, int clsDefOffset) {
		StringWriter stringWriter = new StringWriter();
		List<CodeRef> refs = new ArrayList<>();
		try {
			DexBackedDexFile dexFile = new DexBackedDexFile(null, dexBuf);
			DexBackedClassDef dexBackedClassDef = new DexBackedClassDef(dexFile, clsDefOffset, 0);
			ClassDefinition classDefinition = new ClassDefinition(new BaksmaliOptions(), dexBackedClassDef);
			classDefinition.writeTo(new AnnotatingBaksmaliWriter(stringWriter, refs));
		} catch (Exception e) {
			LOG.error("Error generating smali", e);
			stringWriter.append("Error generating smali code: ");
			stringWriter.append(e.getMessage());
			stringWriter.append(System.lineSeparator());
			e.printStackTrace(new PrintWriter(stringWriter, true));
		}
		return new DisassembledCode(stringWriter.toString(), refs);
	}

	private static final class AnnotatingBaksmaliWriter extends BaksmaliWriter {
		private final StringWriter buffer;
		private final List<CodeRef> refs;

		private AnnotatingBaksmaliWriter(StringWriter writer, List<CodeRef> refs) {
			super(writer);
			this.buffer = writer;
			this.refs = refs;
		}

		private int currentPos() {
			return buffer.getBuffer().length();
		}

		@Override
		protected void writeClass(CharSequence type) throws IOException {
			int start = currentPos();
			super.writeClass(type);
			int end = currentPos();
			if (end > start) {
				refs.add(CodeRef.cls(start, end, type.toString()));
			}
		}

		@Override
		public void writeMethodDescriptor(MethodReference methodReference) throws IOException {
			int start = currentPos();
			super.writeMethodDescriptor(methodReference);
			int arrow = buffer.getBuffer().indexOf("->", start);
			int nameStart = arrow != -1 ? arrow + 2 : start;
			int nameEnd = buffer.getBuffer().indexOf("(", nameStart);
			if (nameEnd > nameStart) {
				StringBuilder desc = new StringBuilder();
				desc.append('(');
				for (CharSequence paramType : methodReference.getParameterTypes()) {
					desc.append(paramType);
				}
				desc.append(')').append(methodReference.getReturnType());
				refs.add(CodeRef.method(
						nameStart,
						nameEnd,
						methodReference.getDefiningClass(),
						methodReference.getName(),
						desc.toString()));
			}
		}

		@Override
		public void writeFieldDescriptor(FieldReference fieldReference) throws IOException {
			int start = currentPos();
			super.writeFieldDescriptor(fieldReference);
			int arrow = buffer.getBuffer().indexOf("->", start);
			int nameStart = arrow != -1 ? arrow + 2 : start;
			int nameEnd = buffer.getBuffer().indexOf(":", nameStart);
			if (nameEnd > nameStart) {
				refs.add(CodeRef.field(
						nameStart,
						nameEnd,
						fieldReference.getDefiningClass(),
						fieldReference.getName(),
						fieldReference.getType()));
			}
		}
	}
}
