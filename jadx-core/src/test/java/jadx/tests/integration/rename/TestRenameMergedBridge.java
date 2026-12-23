package jadx.tests.integration.rename;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import jadx.api.data.impl.JadxCodeData;
import jadx.api.data.impl.JadxCodeRename;
import jadx.api.data.impl.JadxNodeRef;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Rename of a method merged with its bridge should also change method calls
 */
public class TestRenameMergedBridge extends IntegrationTest {

	public static class TestCls {
		public interface Handler<T> {
			void handle(T value);
		}

		public static class TextHandler implements Handler<String> {
			@Override
			public void handle(String value) {
				System.out.println(value);
			}
		}

		public void test(TextHandler handler) {
			handler.handle("a");
		}
	}

	@Test
	public void test() {
		noDebugInfo();
		disableCompilation();
		// every class should be reloaded separately
		getArgs().setMoveInnerClasses(false);
		JadxCodeData codeData = getCodeData();

		ClassNode cls = getClassNode(TestCls.class);
		List<ClassNode> classes = cls.root().getClasses();
		ClassNode interfaceCls = searchCls(classes, TestCls.Handler.class.getName());
		ClassNode handlerCls = searchCls(classes, TestCls.TextHandler.class.getName());
		MethodNode interfaceMth = getMethod(interfaceCls, "handle");
		MethodNode bridgeMth = handlerCls.searchMethodByShortId("handle(Ljava/lang/Object;)V");
		MethodNode mergedMth = handlerCls.searchMethodByShortId("handle(Ljava/lang/String;)V");
		assertThat(cls).code().containsOne(".handle(\"a\");");
		assertThat(handlerCls).code().containsOne("public void handle(String str) {");

		// renames should be saved for the bridge
		assertThat(toJavaMethod(mergedMth).getDefinitionMethod()).isEqualTo(toJavaMethod(bridgeMth));
		assertThat(toJavaMethod(bridgeMth).getDefinitionMethod()).isEqualTo(toJavaMethod(bridgeMth));

		int num = 0;
		for (MethodNode renameMth : List.of(bridgeMth, mergedMth, interfaceMth, bridgeMth)) {
			String newName = "renamed" + num++;
			codeData.setRenames(Collections.singletonList(new JadxCodeRename(JadxNodeRef.forMth(toJavaMethod(renameMth)), newName)));
			jadxDecompiler.reloadCodeData();
			// reload class with a call before class with changed method
			assertThat(cls).reloadCode(this).containsOne("." + newName + "(\"a\");");
			assertThat(interfaceCls).reloadCode(this).containsOne("void " + newName + "(T t);");
			assertThat(handlerCls).reloadCode(this).containsOne("public void " + newName + "(String str) {");
		}

		for (MethodNode resetMth : List.of(bridgeMth, mergedMth)) {
			codeData.setRenames(Collections.singletonList(new JadxCodeRename(JadxNodeRef.forMth(toJavaMethod(bridgeMth)), "renamed")));
			jadxDecompiler.reloadCodeData();
			assertThat(cls).reloadCode(this).containsOne(".renamed(\"a\");");
			assertThat(handlerCls).reloadCode(this).containsOne("public void renamed(String str) {");

			codeData.setRenames(Collections.emptyList());
			toJavaMethod(resetMth).removeAlias();
			jadxDecompiler.reloadCodeData();
			assertThat(cls).reloadCode(this).containsOne(".handle(\"a\");");
			assertThat(interfaceCls).reloadCode(this).containsOne("void handle(T t);");
			assertThat(handlerCls).reloadCode(this).containsOne("public void handle(String str) {");
		}
	}
}
