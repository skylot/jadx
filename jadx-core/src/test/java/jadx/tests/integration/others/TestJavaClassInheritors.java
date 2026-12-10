package jadx.tests.integration.others;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import jadx.api.JadxInternalAccess;
import jadx.api.JavaClass;
import jadx.core.dex.nodes.ClassNode;
import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestJavaClassInheritors extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {
		public interface I {
		}

		public interface J extends I {
		}

		public static class A implements J {
		}

		public static class B extends A {
		}

		public static class C {
		}
	}

	@Test
	public void test() {
		ClassNode cls = getClassNode(TestCls.class);

		assertThat(inheritorNames(cls, "I")).containsExactlyInAnyOrder("J", "A", "B");
		assertThat(inheritorNames(cls, "J")).containsExactlyInAnyOrder("A", "B");
		assertThat(inheritorNames(cls, "A")).containsExactly("B");
		assertThat(inheritorNames(cls, "B")).isEmpty();
		assertThat(inheritorNames(cls, "C")).isEmpty();
	}

	private List<String> inheritorNames(ClassNode outerCls, String innerClsName) {
		ClassNode innerCls = outerCls.getInnerClasses().stream()
				.filter(c -> c.getShortName().equals(innerClsName))
				.findFirst()
				.orElseThrow();
		JavaClass javaClass = JadxInternalAccess.convertClassNode(jadxDecompiler, innerCls);
		return javaClass.getInheritors().stream()
				.map(JavaClass::getName)
				.collect(Collectors.toList());
	}
}
