package jadx.tests.integration.others;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import jadx.api.DecompilationMode;
import jadx.api.ICodeInfo;
import jadx.api.JavaMethod;
import jadx.core.dex.nodes.ClassNode;
import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestSimpleCodeClosestJavaNode extends SmaliTest {
	@Test
	public void testLookupAtGotoLabel() {
		disableCompilation();
		getArgs().setDecompilationMode(DecompilationMode.SIMPLE);
		ClassNode cls = getClassNodeFromSmali();
		JavaMethod tick = toJavaMethod(getMethod(cls, "tick"));
		ICodeInfo codeInfo = cls.getCode();
		Matcher gotoLabel = Pattern.compile("(?m)^\\h+goto (L\\d+)").matcher(codeInfo.getCodeStr());
		assertThat(gotoLabel.find()).as("standalone goto").isTrue();

		int labelStart = gotoLabel.start(1);
		assertThat(jadxDecompiler.getClosestJavaNode(codeInfo, labelStart)).isEqualTo(tick);
		assertThat(jadxDecompiler.getClosestJavaNode(codeInfo, labelStart + 1)).isEqualTo(tick);
	}
}
