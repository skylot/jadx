package jadx.gui.device.debugger.smali;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.gui.JadxWrapper;
import jadx.gui.device.debugger.DbgUtils;
import jadx.gui.utils.CacheObject;
import jadx.tests.api.SmaliTest;

import static org.assertj.core.api.Assertions.assertThat;

class DbgSmaliTest extends SmaliTest {
	private static final Logger LOG = LoggerFactory.getLogger(DbgSmaliTest.class);

	@BeforeEach
	public void initProject() {
		setCurrentProject("jadx-gui");
	}

	@Test
	void testSwitch() {
		disableCompilation();
		ClassNode cls = getClassNodeFromSmali("switch", "SwitchTest");
		Smali disasm = Smali.disassemble(cls);
		LOG.debug("{}", disasm.getCode());
	}

	@Test
	void testParams() {
		disableCompilation();
		ClassNode cls = getClassNodeFromSmali("params", "ParamsTest");
		Smali disasm = Smali.disassemble(cls);
		String code = disasm.getCode();
		LOG.debug("{}", code);
		assertThat(code)
				.doesNotContain("Failed to write method")
				.doesNotContain(".param p1")
				.contains(".local p1, \"arg0\":Landroid/widget/AdapterView;, \"Landroid/widget/AdapterView<*>;\"");
	}

	@Test
	void testCacheResetOnProjectChange() {
		disableCompilation();
		ClassNode first = getClassNodeFromSmali("cache_first", "CacheTest");
		assertThat(DbgUtils.getSmaliCode(first)).contains("first()I");

		new CacheObject(new JadxWrapper(null)).reset();

		ClassNode second = getClassNodeFromSmali("cache_second", "CacheTest");
		assertThat(DbgUtils.getSmaliCode(second))
				.contains("second()I")
				.doesNotContain("first()I");
	}

	@Test
	void testReturnTypeFromOwnMethod() {
		disableCompilation();
		ClassNode cls = getClassNodeFromSmali("cache_first", "CacheTest");
		Smali smali = Smali.disassemble(cls);
		MethodNode mth = cls.searchMethodByShortId("first()I");
		assertThat(mth).isNotNull();
		SmaliMethodNode smaliMth = smali.getMethodNode(mth.getMethodInfo().getRawFullId());
		InsnNode returnInsn = smaliMth.getInsnNode(1);
		assertThat(returnInsn.getType()).isEqualTo(InsnType.RETURN);
		assertThat(((RegisterArg) returnInsn.getArg(0)).getInitType()).isEqualTo(ArgType.INT);
	}
}
