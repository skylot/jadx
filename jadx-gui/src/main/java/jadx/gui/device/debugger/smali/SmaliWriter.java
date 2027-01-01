package jadx.gui.device.debugger.smali;

import jadx.api.ICodeInfo;
import jadx.api.JadxArgs;
import jadx.api.impl.SimpleCodeInfo;
import jadx.api.impl.SimpleCodeWriter;
import jadx.core.dex.nodes.ClassNode;

public class SmaliWriter extends SimpleCodeWriter {

	private int line = 0;
	private final ClassNode cls;

	public SmaliWriter(ClassNode cls) {
		super(buildArgs(cls));
		this.cls = cls;
	}

	private static JadxArgs buildArgs(ClassNode cls) {
		JadxArgs rootArgs = cls.root().getArgs();
		JadxArgs args = new JadxArgs();
		args.setInsertDebugLines(rootArgs.isInsertDebugLines());
		args.setCodeIndentStr(rootArgs.getCodeIndentStr());
		args.setCodeNewLineStr("\n");
		return args;
	}

	public ClassNode getClassNode() {
		return cls;
	}

	@Override
	protected void addLine() {
		super.addLine();
		line++;
	}

	@Override
	public int getLine() {
		return line;
	}

	@Override
	public ICodeInfo finish() {
		return new SimpleCodeInfo(buf.toString());
	}
}
