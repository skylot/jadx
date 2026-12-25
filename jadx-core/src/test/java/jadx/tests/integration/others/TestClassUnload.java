package jadx.tests.integration.others;

import java.util.ArrayList;
import java.util.List;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import jadx.core.dex.nodes.ClassNode;
import jadx.tests.api.SmaliTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code generated after a class was unloaded must be the same as before.
 */
public class TestClassUnload extends SmaliTest {

	public static class TestCls {
		private static final String KEY = "key";
		private int count;

		private class Item {
			private String name = "";
		}

		public List<String> test(final int value) {
			final List<String> list = new ArrayList<>();
			new Runnable() {
				@Override
				public void run() {
					count++;
					list.add(KEY + new Item().name + value);
				}
			}.run();
			return list;
		}

		public void check() {
			assertThat(test(1)).containsExactly("key1");
		}
	}

	/**
	 * JavaClass.unload(), used by jadx-gui after a rename which changes many classes
	 */
	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.JAVA8 })
	public void testUnloadCode() {
		ClassNode cls = getClassNode(TestCls.class);
		String code = cls.getCode().getCodeStr();
		assertThat(code).contains("new Runnable() {");

		cls.unloadCode();
		assertSameCode(cls, code);
	}

	/**
	 * Used by jadx-gui when the search dialog is closed, here for a class which code is not cached
	 */
	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.JAVA8 })
	public void testUnload() {
		ClassNode cls = getClassNode(TestCls.class);
		String code = cls.getCode().getCodeStr();
		assertThat(code).contains("new Runnable() {");

		unload(cls);
		assertSameCode(cls, code);
	}

	@Test
	public void testUnloadAnonymousInstanceField() {
		ClassNode cls = getClassNodeFromSmaliFiles("inline", "TestInstanceLambda", "TestCls");
		String code = cls.getCode().getCodeStr();
		assertThat(code).contains("new Function<T, T>() {");

		unload(cls);
		assertSameCode(cls, code);
	}

	private static void unload(ClassNode cls) {
		cls.root().unloadClasses();
		cls.root().getCodeCache().remove(cls.getRawName());
	}

	private static void assertSameCode(ClassNode cls, String expected) {
		assertThat(removeComments(cls.decompile().getCodeStr())).isEqualTo(removeComments(expected));
		Assertions.assertThat(cls.getInlinedClasses()).doesNotHaveDuplicates();
	}

	private static String removeComments(String code) {
		return code.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//.*", "").replaceAll("\\s*\\n", "\n");
	}
}
