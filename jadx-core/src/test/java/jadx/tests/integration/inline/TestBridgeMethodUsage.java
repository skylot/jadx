package jadx.tests.integration.inline;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import jadx.api.JavaClass;
import jadx.api.JavaMethod;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Method merged with its bridge should be handled as a single method (#3174)
 */
public class TestBridgeMethodUsage extends IntegrationTest {

	public static class TestCls {
		public interface Handler<T> {
			void handle(T value);
		}

		public static class TextHandler implements Handler<String> {
			@Override
			public void handle(String value) {
				System.out.println(value);
			}

			public void other(String value) {
				System.out.println(value);
			}
		}

		public static class NumberHandler implements Handler<Integer> {
			@Override
			public void handle(Integer value) {
				System.out.println(value);
			}
		}

		public void test(TextHandler handler) {
			handler.handle("a");
			handler.other("b");
		}
	}

	@Test
	public void test() {
		noDebugInfo();
		ClassNode cls = getClassNode(TestCls.class);
		ClassNode handlerCls = searchCls(cls.getInnerClasses(), "TextHandler");
		MethodNode bridgeMth = handlerCls.searchMethodByShortId("handle(Ljava/lang/Object;)V");
		MethodNode mergedMth = handlerCls.searchMethodByShortId("handle(Ljava/lang/String;)V");
		MethodNode notUsedBridgeMth =
				searchCls(cls.getInnerClasses(), "NumberHandler").searchMethodByShortId("handle(Ljava/lang/Object;)V");
		MethodNode interfaceMth = getMethod(searchCls(cls.getInnerClasses(), "Handler"), "handle");
		MethodNode otherMth = getMethod(handlerCls, "other");

		String code = cls.getCode().getCodeStr();
		assertThat(cls).code().containsOnlyOnce("public void handle(String str) {");
		int callPos = code.indexOf("handle(\"a\")");
		int defPos = code.indexOf("handle(String str)");

		JavaClass javaCls = toJavaClass(cls);
		for (MethodNode mth : List.of(bridgeMth, mergedMth, interfaceMth)) {
			JavaMethod javaMth = toJavaMethod(mth);
			assertThat(javaMth.getOverrideRelatedMethods())
					.as("related methods for %s", mth)
					.containsExactlyInAnyOrder(
							toJavaMethod(bridgeMth), toJavaMethod(mergedMth), toJavaMethod(interfaceMth), toJavaMethod(notUsedBridgeMth));
			assertThat(searchUsage(javaCls, javaMth)).as("usage of %s", mth).containsExactly(callPos);
		}
		// definition is linked to the bridge method
		assertThat(toJavaMethod(bridgeMth).getDefPos()).isEqualTo(defPos);
		assertThat(toJavaMethod(mergedMth).getDefPos()).isEqualTo(defPos);

		// not changed for other methods
		assertThat(toJavaMethod(otherMth).getOverrideRelatedMethods()).isEmpty();
		assertThat(searchUsage(javaCls, toJavaMethod(otherMth))).containsExactly(code.indexOf("other(\"b\")"));
	}

	@Test
	public void testDefPosAfterReload() {
		noDebugInfo();
		ClassNode cls = getClassNode(TestCls.class);
		JavaMethod mergedMth =
				toJavaMethod(searchCls(cls.getInnerClasses(), "TextHandler").searchMethodByShortId("handle(Ljava/lang/String;)V"));
		int defPos = mergedMth.getDefPos();
		assertThat(defPos).isEqualTo(cls.getCode().getCodeStr().indexOf("handle(String str)"));

		// change positions of all methods
		addClsRename(TestCls.class.getName(), "TestClsWithLongName");
		jadxDecompiler.reloadCodeData();
		String code = cls.reloadCode().getCodeStr();
		assertThat(mergedMth.getDefPos())
				.isEqualTo(code.indexOf("handle(String str)"))
				.isNotEqualTo(defPos);
	}

	/**
	 * Same search as in the usage dialog
	 */
	private static List<Integer> searchUsage(JavaClass topCls, JavaMethod javaMth) {
		List<JavaMethod> relatedMths = javaMth.getOverrideRelatedMethods();
		Stream<JavaMethod> searchMths = relatedMths.isEmpty() ? Stream.of(javaMth) : relatedMths.stream();
		return searchMths
				.filter(m -> !m.getUseIn().isEmpty())
				.flatMap(m -> topCls.getUsePlacesFor(topCls.getCodeInfo(), m).stream())
				.sorted()
				.collect(Collectors.toList());
	}
}
