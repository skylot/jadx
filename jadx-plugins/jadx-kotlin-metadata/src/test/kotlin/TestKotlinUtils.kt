package jadx.plugins.kotlin.metadata.tests

import jadx.plugins.kotlin.metadata.utils.KotlinUtils
import jadx.tests.api.SmaliTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class TestKotlinUtils : SmaliTest() {

	@Test
	fun testParseDefaultMethods() {
		val cls = getClassNodeFromSmaliFiles("deobf", "TestKotlinUtils", "a")

		val renames = KotlinUtils.parseDefaultMethods(cls)

		assertThat(renames).hasSize(1)
		val rename = renames.single()
		assertThat(rename.mth.alias).isEqualTo("foo\$default")
		assertThat(rename.alias).isEqualTo("foo\$default")
	}

	@Test
	fun testParseDefaultMethodsWithoutExitBlockDominator() {
		val cls = getClassNodeFromSmaliFiles("deobf", "TestKotlinUtils", "a")
		val mth = cls.methods.single { it.alias == "bar\$default" }
		// the method has no return: exit block is unreachable, so it has no immediate dominator
		assertThat(mth.exitBlock.iDom).isNull()

		val renames = KotlinUtils.parseDefaultMethods(cls)

		assertThat(renames.map { it.mth.alias }).doesNotContain("bar\$default")
	}
}
