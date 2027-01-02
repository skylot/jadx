package jadx.tests.integration.others;

import jadx.core.dex.nodes.ClassNode;
import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Class used only as a class literal ('Cls.class') must be added to usage info
 */
public class TestUsageClassConst extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {

		public static class FieldCls {
		}

		public static class ArrayCls {
		}

		public static class MethodCls {
		}

		public static class UnusedCls {
		}

		public static final Class<?> CLS = FieldCls.class;
		public static final Class<?> ARRAY = ArrayCls[].class;

		public String test() {
			return MethodCls.class.getName() + "str" + 7;
		}
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void test() {
		ClassNode cls = getClassNode(TestCls.class);

		assertThat(searchCls(cls.getInnerClasses(), "FieldCls").getUseIn()).containsExactly(cls);
		assertThat(searchCls(cls.getInnerClasses(), "ArrayCls").getUseIn()).containsExactly(cls);

		ClassNode methodCls = searchCls(cls.getInnerClasses(), "MethodCls");
		assertThat(methodCls.getUseIn()).containsExactly(cls);
		assertThat(methodCls.getUseInMth()).containsExactly(getMethod(cls, "test"));

		assertThat(searchCls(cls.getInnerClasses(), "UnusedCls").getUseIn()).isEmpty();

		assertThat(cls)
				.code()
				.containsOne("CLS = FieldCls.class;")
				.containsOne("ARRAY = ArrayCls[].class;")
				.containsOne("MethodCls.class.getName()");
	}
}
