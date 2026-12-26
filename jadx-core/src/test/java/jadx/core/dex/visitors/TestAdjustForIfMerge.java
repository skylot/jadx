package jadx.core.dex.visitors;

import java.util.IdentityHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

// issue #2951
class TestAdjustForIfMerge extends IntegrationTest {

	public static class TestCls {
		public int test(int x, boolean a, boolean b) {
			if (a) {
				x = x + 1;
			}
			if (b) {
				return x + 2;
			}
			return x + 3;
		}
	}

	@Test
	void testNoDuplicateInsnInstances() {
		ClassNode cls = getClassNode(TestCls.class);
		MethodNode mth = cls.searchMethodByShortName("test");
		assertThat(mth).isNotNull();

		Map<InsnNode, BlockNode> seen = new IdentityHashMap<>();
		for (BlockNode block : mth.getBasicBlocks()) {
			for (InsnNode insn : block.getInstructions()) {
				BlockNode prev = seen.put(insn, block);
				assertThat(prev)
						.withFailMessage("Duplicate InsnNode %s in %s and %s", insn, prev, block)
						.isNull();
			}
		}
		assertThat(cls).code().doesNotContain("JADX WARN: Failed");
	}
}
