package jadx.core.utils;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

public class ImmutableListTest {

	@Test
	public void lastIndexOfElementOnlyAtIndex0() {
		String[] arr = new String[] { "a", "b", "c" };
		ImmutableList<String> list = new ImmutableList<>(arr);
		// "a" is at index 0 only; lastIndexOf should return 0
		assertEquals(0, list.lastIndexOf("a"));
	}

	@Test
	public void lastIndexOfElementAtIndex0AndLater() {
		String[] arr = new String[] { "a", "b", "a" };
		ImmutableList<String> list = new ImmutableList<>(arr);
		// "a" is at index 0 and 2; lastIndexOf should return 2
		assertEquals(2, list.lastIndexOf("a"));
	}

	@Test
	public void lastIndexOfElementNotPresent() {
		String[] arr = new String[] { "a", "b", "c" };
		ImmutableList<String> list = new ImmutableList<>(arr);
		assertEquals(-1, list.lastIndexOf("z"));
	}

	@Test
	public void lastIndexOfSingleElementList() {
		String[] arr = new String[] { "only" };
		ImmutableList<String> list = new ImmutableList<>(arr);
		assertEquals(0, list.lastIndexOf("only"));
	}

	@Test
	public void toArrayTyped() {
		List<String> list = new ImmutableList<>(Arrays.asList("a", "b", "c"));
		String[] res = list.toArray(new String[0]);
		assertArrayEquals(new String[] { "a", "b", "c" }, res);
	}

	@Test
	public void toArrayUsesProvidedArray() {
		List<String> list = new ImmutableList<>(Arrays.asList("a", "b"));
		String[] target = new String[] { "x", "x", "x" };
		String[] res = list.toArray(target);
		assertSame(target, res);
		assertEquals("a", target[0]);
		assertEquals("b", target[1]);
		assertNull(target[2]);
	}

	@Test
	public void toArrayObject() {
		String[] arr = new String[] { "a", "b" };
		Object[] res = new ImmutableList<>(arr).toArray();
		assertEquals(Object[].class, res.getClass());
		assertArrayEquals(arr, res);
	}
}
