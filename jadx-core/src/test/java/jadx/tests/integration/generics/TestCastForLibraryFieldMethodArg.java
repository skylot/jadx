package jadx.tests.integration.generics;

import java.util.ArrayList;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestCastForLibraryFieldMethodArg extends IntegrationTest {

	@SuppressWarnings({ "rawtypes", "unchecked", "checkstyle:IllegalType" })
	public static class TestCls {
		final ArrayList<CharSequence> target = new ArrayList<>();
		final ArrayList source = new ArrayList();

		public void test() {
			((ArrayList) target).add((Iterable) source.get(0)); // cast to CharSequence removed in bytecode
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("this.target.add((CharSequence) ((Iterable) this.source.get(0)));");
	}
}
