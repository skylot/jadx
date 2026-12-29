package jadx.tests.integration.rename;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import jadx.api.data.impl.JadxCodeRename;
import jadx.api.data.impl.JadxNodeRef;
import jadx.core.dex.nodes.ClassNode;
import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Rename of a method in a parent class should always change overriding methods (#1885)
 */
public class TestOverrideRenameAfterReload extends IntegrationTest {

	public static class TestCls {
		public abstract static class Parent {
			public abstract void onError(String msg);
		}

		public static class Child extends Parent {
			@Override
			public void onError(String msg) {
				System.out.println(msg);
			}
		}

		public static class OtherChild extends Parent {
			@Override
			public void onError(String msg) {
				throw new IllegalStateException(msg);
			}
		}

		public void test(Parent parent) {
			parent.onError("a");
		}
	}

	@Test
	public void test() {
		noDebugInfo();
		disableCompilation();
		// every class should be reloaded separately
		getArgs().setMoveInnerClasses(false);
		getCodeData();

		ClassNode cls = getClassNode(TestCls.class);
		List<ClassNode> classes = cls.root().getClasses();
		ClassNode parentCls = searchCls(classes, TestCls.Parent.class.getName());
		ClassNode childCls = searchCls(classes, TestCls.Child.class.getName());
		ClassNode otherChildCls = searchCls(classes, TestCls.OtherChild.class.getName());
		assertThat(childCls).code().containsOne("void onError(String str)");

		for (int i = 0; i < 3; i++) {
			String newName = "renamed" + i;
			JadxNodeRef mthRef = JadxNodeRef.forMth(toJavaMethod(getMethod(parentCls, "onError")));
			getCodeData().setRenames(Collections.singletonList(new JadxCodeRename(mthRef, newName)));
			jadxDecompiler.reloadCodeData();

			assertThat(cls).reloadCode(this).containsOne("." + newName + "(\"a\");");
			assertThat(childCls).reloadCode(this).containsOne("public void " + newName + "(String str) {");
			assertThat(otherChildCls).reloadCode(this).containsOne("public void " + newName + "(String str) {");
			// methods in parent class will be created again
			assertThat(parentCls).reloadCode(this).containsOne("public abstract void " + newName + "(String str);");
		}
	}
}
