package jadx.tests.integration.rename;

import java.util.List;

import org.junit.jupiter.api.Test;

import jadx.api.data.ICodeRename;
import jadx.api.data.IJavaNodeRef.RefType;
import jadx.api.data.impl.JadxCodeData;
import jadx.api.data.impl.JadxCodeRename;
import jadx.api.data.impl.JadxNodeRef;
import jadx.core.dex.nodes.ClassNode;
import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestVarNameFromRenamedMethod extends IntegrationTest {

	public static class TestCls {
		public static class Base {
			public int a(int x) {
				return x + 1;
			}

			public int b() {
				return 42;
			}
		}

		public static class Sub extends Base {
		}

		public int test(Sub sub, int v) {
			int r1 = sub.a(v);
			int r2 = sub.b();
			System.out.println(r1);
			System.out.println(r2);
			return r1 + r2;
		}
	}

	@Test
	public void test() {
		noDebugInfo();
		getArgs().setDeobfuscationOn(false);

		String baseClsId = TestCls.Base.class.getName();
		JadxCodeData codeData = new JadxCodeData();
		codeData.setRenames(List.of(
				new JadxCodeRename(new JadxNodeRef(RefType.METHOD, baseClsId, "a(I)I"), "compute"),
				new JadxCodeRename(new JadxNodeRef(RefType.METHOD, baseClsId, "b()I"), "getCount")));
		getArgs().setCodeData(codeData);

		ClassNode cls = getClassNode(TestCls.class);
		assertThat(cls)
				.code()
				.containsOne("int iCompute = sub.compute(")
				.containsOne("int count = sub.getCount();")
				.doesNotContain("iA")
				.doesNotContain("iB");
	}

	@Test
	public void testReloadAfterRename() {
		noDebugInfo();
		getArgs().setDeobfuscationOn(false);

		JadxCodeData codeData = new JadxCodeData();
		getArgs().setCodeData(codeData);

		ClassNode cls = getClassNode(TestCls.class);
		assertThat(cls)
				.code()
				.containsOne("int iA = sub.a(")
				.containsOne("int iB = sub.b();");

		String baseClsId = TestCls.Base.class.getName();
		List<ICodeRename> renames = List.of(
				new JadxCodeRename(new JadxNodeRef(RefType.METHOD, baseClsId, "a(I)I"), "compute"),
				new JadxCodeRename(new JadxNodeRef(RefType.METHOD, baseClsId, "b()I"), "getCount"));
		codeData.setRenames(renames);
		jadxDecompiler.reloadCodeData();

		assertThat(cls)
				.reloadCode(this)
				.containsOne("int iCompute = sub.compute(")
				.containsOne("int count = sub.getCount();")
				.doesNotContain("iA")
				.doesNotContain("iB");
	}
}
