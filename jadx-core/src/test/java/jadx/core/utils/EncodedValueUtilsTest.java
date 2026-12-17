package jadx.core.utils;

import org.junit.jupiter.api.Test;

import jadx.api.JadxArgs;
import jadx.api.plugins.input.data.annotations.EncodedType;
import jadx.api.plugins.input.data.annotations.EncodedValue;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.LiteralArg;
import jadx.core.dex.nodes.RootNode;

import static org.assertj.core.api.Assertions.assertThat;

class EncodedValueUtilsTest {

	@Test
	public void convertBooleanToInsnArg() {
		RootNode root = new RootNode(new JadxArgs());
		InsnArg trueArg = EncodedValueUtils.convertToInsnArg(root, new EncodedValue(EncodedType.ENCODED_BOOLEAN, true));
		InsnArg falseArg = EncodedValueUtils.convertToInsnArg(root, new EncodedValue(EncodedType.ENCODED_BOOLEAN, false));
		assertThat(((LiteralArg) trueArg).getLiteral()).isEqualTo(1);
		assertThat(((LiteralArg) falseArg).getLiteral()).isEqualTo(0);
	}
}
