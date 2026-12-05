package jadx.core.xmlgen;

import java.text.Normalizer;

import jadx.core.deobf.NameMapper;

import static jadx.core.deobf.NameMapper.*;

class ResNameUtils {

	private ResNameUtils() {
	}

	/**
	 * Sanitizes the name so that it can be used as a resource name.
	 * By resource name is meant that:
	 * <ul>
	 * <li>It can be used by aapt2 as a resource entry name.
	 * <li>It can be converted to a valid R class field name.
	 * </ul>
	 * <p>
	 * If the {@code name} is already a valid resource name, the method returns it unchanged.
	 * If not, the method creates a valid resource name based on {@code name}, appends the
	 * {@code postfix}, and returns the result.
	 */
	static String sanitizeAsResourceName(String name, String postfix, boolean allowNonPrintable) {
		if (name.isEmpty()) {
			return postfix;
		}

		StringBuilder sb = new StringBuilder(name.length() + 1);
		boolean nameChanged = false;

		int cp = name.codePointAt(0);
		if (isValidResourceNameStart(cp, allowNonPrintable)) {
			sb.appendCodePoint(cp);
		} else {
			sb.append('_');
			nameChanged = true;

			if (isValidResourceNamePart(cp, allowNonPrintable)) {
				sb.appendCodePoint(cp);
			}
		}

		for (int i = Character.charCount(cp); i < name.length(); i += Character.charCount(cp)) {
			cp = name.codePointAt(i);
			if (isValidResourceNamePart(cp, allowNonPrintable)) {
				sb.appendCodePoint(cp);
			} else {
				sb.append('_');
				nameChanged = true;
			}
		}

		String sanitizedName = sb.toString();
		if (NameMapper.isReserved(sanitizedName)) {
			nameChanged = true;
		}

		return nameChanged
				? sanitizedName + postfix
				: sanitizedName;
	}

	/**
	 * Converts the resource name to a field name of the R class.
	 */
	static String convertToRFieldName(String resourceName) {
		return resourceName.replace('.', '_');
	}

	/**
	 * Determines whether the code point may be part of a resource name as the first character (aapt2 +
	 * R class gen).
	 */
	private static boolean isValidResourceNameStart(int codePoint, boolean allowNonPrintable) {
		return (allowNonPrintable || isPrintableAsciiCodePoint(codePoint))
				&& (isValidAapt2ResourceNameStart(codePoint) && isValidIdentifierStart(codePoint));
	}

	/**
	 * Determines whether the code point may be part of a resource name as other than the first
	 * character
	 * (aapt2 + R class gen).
	 */
	private static boolean isValidResourceNamePart(int codePoint, boolean allowNonPrintable) {
		return (allowNonPrintable || isPrintableAsciiCodePoint(codePoint))
				&& ((isValidAapt2ResourceNamePart(codePoint) && isValidIdentifierPart(codePoint)) || codePoint == '.');
	}

	/**
	 * Determines whether the code point may be part of a resource name as the first character (aapt2).
	 * <p>
	 * Source: <a href=
	 * "https://cs.android.com/android/platform/superproject/+/android15-release:frameworks/base/tools/aapt2/text/Unicode.cpp;l=112">aapt2/text/Unicode.cpp#L112</a>
	 */
	private static boolean isValidAapt2ResourceNameStart(int codePoint) {
		return isXidStart(codePoint) || codePoint == '_';
	}

	/**
	 * Determines whether the code point may be part of a resource name as other than the first
	 * character (aapt2).
	 * <p>
	 * Source: <a href=
	 * "https://cs.android.com/android/platform/superproject/+/android15-release:frameworks/base/tools/aapt2/text/Unicode.cpp;l=118">aapt2/text/Unicode.cpp#L118</a>
	 */
	private static boolean isValidAapt2ResourceNamePart(int codePoint) {
		return isXidContinue(codePoint) || codePoint == '.' || codePoint == '-';
	}

	/**
	 * XID_Start is ID_Start without the characters whose NFKC form is no longer
	 * an identifier start followed by identifier parts (UAX #31, section 5.1).
	 */
	private static boolean isXidStart(int codePoint) {
		if (!Character.isUnicodeIdentifierStart(codePoint)) {
			return false;
		}
		if (codePoint < 0x80) {
			return true;
		}
		String normalized = nfkc(codePoint);
		int first = normalized.codePointAt(0);
		return Character.isUnicodeIdentifierStart(first)
				&& normalized.codePoints().skip(1).allMatch(ResNameUtils::isIdContinue);
	}

	/**
	 * XID_Continue is ID_Continue without the characters whose NFKC form
	 * contains code points that are not identifier parts (UAX #31, section 5.1).
	 */
	private static boolean isXidContinue(int codePoint) {
		if (!isIdContinue(codePoint)) {
			return false;
		}
		if (codePoint < 0x80) {
			return true;
		}
		return nfkc(codePoint).codePoints().allMatch(ResNameUtils::isIdContinue);
	}

	private static boolean isIdContinue(int codePoint) {
		return Character.isUnicodeIdentifierPart(codePoint) && !Character.isIdentifierIgnorable(codePoint);
	}

	private static String nfkc(int codePoint) {
		return Normalizer.normalize(new String(Character.toChars(codePoint)), Normalizer.Form.NFKC);
	}
}
