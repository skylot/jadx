package jadx.api.plugins.input.data;

import java.util.Collections;
import java.util.List;

import org.jetbrains.annotations.Nullable;

public class DisassembledCode {
	private final String code;
	private final List<CodeRef> refs;

	public DisassembledCode(String code, List<CodeRef> refs) {
		this.code = code;
		this.refs = refs.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(refs);
	}

	public static DisassembledCode plain(String code) {
		return new DisassembledCode(code, Collections.emptyList());
	}

	public String getCode() {
		return code;
	}

	public List<CodeRef> getRefs() {
		return refs;
	}

	public enum RefType {
		CLASS,
		METHOD,
		FIELD
	}

	public static final class CodeRef {
		private final int startOffset;
		private final int endOffset;
		private final RefType type;
		private final String ownerClass;
		@Nullable
		private final String name;
		@Nullable
		private final String descriptor;

		private CodeRef(int startOffset, int endOffset, RefType type, String ownerClass,
				@Nullable String name, @Nullable String descriptor) {
			this.startOffset = startOffset;
			this.endOffset = endOffset;
			this.type = type;
			this.ownerClass = ownerClass;
			this.name = name;
			this.descriptor = descriptor;
		}

		public static CodeRef cls(int startOffset, int endOffset, String classDescriptor) {
			return new CodeRef(startOffset, endOffset, RefType.CLASS, classDescriptor, null, null);
		}

		public static CodeRef method(int startOffset, int endOffset, String ownerClass, String name, String descriptor) {
			return new CodeRef(startOffset, endOffset, RefType.METHOD, ownerClass, name, descriptor);
		}

		public static CodeRef field(int startOffset, int endOffset, String ownerClass, String name, String descriptor) {
			return new CodeRef(startOffset, endOffset, RefType.FIELD, ownerClass, name, descriptor);
		}

		public int getStartOffset() {
			return startOffset;
		}

		public int getEndOffset() {
			return endOffset;
		}

		public RefType getType() {
			return type;
		}

		public String getOwnerClass() {
			return ownerClass;
		}

		public @Nullable String getName() {
			return name;
		}

		public @Nullable String getDescriptor() {
			return descriptor;
		}
	}
}
