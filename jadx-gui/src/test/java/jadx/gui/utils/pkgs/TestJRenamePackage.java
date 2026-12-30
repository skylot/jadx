package jadx.gui.utils.pkgs;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TestJRenamePackage {

	@Test
	void isValidName() {
		valid("foo");
		valid("foo.bar");
		valid(".bar");

		invalid("");
		invalid("0foo");
		invalid("foo.");
		invalid("do");
		invalid("foo.if");
		invalid("foo.if.bar");
	}

	@Test
	void resolveSyntheticTargetName() {
		assertThat(JRenamePackage.resolveSyntheticTargetName("a", "b")).isEqualTo("b");
		assertThat(JRenamePackage.resolveSyntheticTargetName("a.b", "c")).isEqualTo("a.c");
		assertThat(JRenamePackage.resolveSyntheticTargetName("a.b", "x.y")).isEqualTo("x.y");
		assertThat(JRenamePackage.resolveSyntheticTargetName("a.b", ".x")).isEqualTo("x");
		assertThat(JRenamePackage.resolveSyntheticTargetName("a.b", "x/y")).isEqualTo("x.y");
	}

	@Test
	void replacePackagePrefix() {
		assertThat(JRenamePackage.replacePackagePrefix("a.b", "a.b", "x.y")).isEqualTo("x.y");
		assertThat(JRenamePackage.replacePackagePrefix("a.b.c", "a.b", "x.y")).isEqualTo("x.y.c");
		assertThat(JRenamePackage.replacePackagePrefix("a.bc", "a.b", "x.y")).isEqualTo("a.bc");
		assertThat(JRenamePackage.replacePackagePrefix("other.pkg", "a.b", "x.y")).isEqualTo("other.pkg");
	}

	private void valid(String name) {
		assertThat(JRenamePackage.isValidPackageName(name))
				.as("expect valid: %s", name)
				.isTrue();
	}

	private void invalid(String name) {
		assertThat(JRenamePackage.isValidPackageName(name))
				.as("expect invalid: %s", name)
				.isFalse();
	}
}
