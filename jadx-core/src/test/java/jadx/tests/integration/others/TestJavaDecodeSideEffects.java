package jadx.tests.integration.others;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import jadx.api.plugins.input.insns.InsnIndexType;
import jadx.core.dex.nodes.ClassNode;
import jadx.tests.api.RaungTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Opcode and index type of 'ldc' and 'wide' instructions are known only after decode,
 * getters must return correct values without explicit 'decode' call
 */
public class TestJavaDecodeSideEffects extends RaungTest {

	@Test
	public void test() {
		ClassNode cls = getClassNodeFromRaung();

		List<String> opcodes = new ArrayList<>();
		List<String> types = new ArrayList<>();
		getMethod(cls, "test").getCodeReader().visitInstructions(insn -> {
			if (insn.getIndexType() == InsnIndexType.TYPE_REF) {
				insn.decode(); // second decode for 'ldc'
				types.add(insn.getIndexAsType());
			}
			opcodes.add(insn.getOpcode().name());
		});
		assertThat(types).containsExactly("Ljava/lang/Runnable;", "Ljava/lang/Object;");
		assertThat(opcodes).containsExactly(
				"CONST", // ldc 100000
				"MOVE", // wide istore
				"ADD_INT_LIT", // wide iinc
				"CONST_STRING", "NOP",
				"CONST_CLASS", "NOP",
				"CONST_WIDE", "NOP",
				"MOVE", "NOP", // wide iload
				"NEW_INSTANCE", "NOP",
				"RETURN_VOID");

		// first instruction in 'catch' must be decoded only after stack was set
		assertThat(cls).code().containsOne("return e.getMessage().length();");
	}
}
