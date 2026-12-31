package jadx.gui.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jadx.api.JavaClass;
import jadx.api.JavaField;
import jadx.api.JavaMethod;
import jadx.api.JavaNode;
import jadx.api.JavaPackage;
import jadx.api.JavaVariable;
import jadx.api.metadata.ICodeNodeRef;
import jadx.core.utils.exceptions.JadxRuntimeException;
import jadx.gui.JadxWrapper;
import jadx.gui.treemodel.JClass;
import jadx.gui.treemodel.JField;
import jadx.gui.treemodel.JMethod;
import jadx.gui.treemodel.JNode;
import jadx.gui.treemodel.JPackage;
import jadx.gui.treemodel.JVariable;

public class JNodeCache {
	private final JadxWrapper wrapper;
	private final Map<ICodeNodeRef, JNode> cache = new ConcurrentHashMap<>();

	public JNodeCache(JadxWrapper wrapper) {
		this.wrapper = wrapper;
	}

	public JNode makeFrom(ICodeNodeRef nodeRef) {
		if (nodeRef == null) {
			return null;
		}
		// don't use 'computeIfAbsent' method here, it will cause 'Recursive update' exception
		JNode jNode = cache.get(nodeRef);
		if (jNode == null) {
			jNode = convert(nodeRef);
			if (jNode != null) {
				cache.put(jNode.getJavaNode().getCodeNodeRef(), jNode);
			}
		} else if (jNode.getJavaNode().getCodeNodeRef() != nodeRef) {
			JavaNode javaNode = wrapper.getDecompiler().getJavaNodeByRef(nodeRef);
			if (javaNode == null) {
				return null;
			}
			if (jNode.getJavaNode() != javaNode) {
				jNode = convert(javaNode);
				cache.put(javaNode.getCodeNodeRef(), jNode);
			}
		}
		return jNode;
	}

	public void put(ICodeNodeRef nodeRef, JNode jNode) {
		cache.put(nodeRef, jNode);
	}

	public void put(JavaNode javaNode, JNode jNode) {
		cache.put(javaNode.getCodeNodeRef(), jNode);
	}

	public JNode makeFrom(JavaNode javaNode) {
		if (javaNode == null) {
			return null;
		}
		return makeFrom(javaNode.getCodeNodeRef());
	}

	public JClass makeFrom(JavaClass javaCls) {
		if (javaCls == null) {
			return null;
		}
		ICodeNodeRef nodeRef = javaCls.getCodeNodeRef();
		JClass jCls = (JClass) cache.get(nodeRef);
		if (jCls == null || jCls.getCls() != javaCls) {
			jCls = convert(javaCls);
			cache.put(nodeRef, jCls);
		}
		return jCls;
	}

	public JPackage newJPackage(JavaPackage javaPkg, String fullName, boolean synthetic, boolean pkgEnabled, List<JClass> classes) {
		JPackage jPackage = new JPackage(javaPkg, fullName, pkgEnabled, classes, new ArrayList<>(), synthetic);
		put(javaPkg, jPackage);
		return jPackage;
	}

	public void remove(JavaNode javaNode) {
		cache.remove(javaNode.getCodeNodeRef());
	}

	public void removeWholeClass(JavaClass javaCls) {
		remove(javaCls);
		/*
		 * These javaCls.get...() calls require the class to be loaded, or will force it to load, generating
		 * a potentially large decompilation task if needed, before throwing away that work when the class
		 * is unloaded. To avoid this, which is very slow, we only bother to remove things from the cache if
		 * the class is already loaded. If it's not then there either isn't going to be anything relevant in
		 * the node cache or decompilation would regenerate the cache anyway.
		 */
		// if (true) {
		if (!javaCls.loadingWouldRequireDecompilation()) {
			javaCls.getMethods().forEach(this::remove);
			javaCls.getFields().forEach(this::remove);
			javaCls.getInnerClasses().forEach(this::remove);
			javaCls.getInlinedClasses().forEach(this::remove);
		}
	}

	public void reset() {
		cache.clear();
	}

	private JClass convert(JavaClass cls) {
		JavaClass parentCls = cls.getDeclaringClass();
		if (parentCls == cls) {
			return new JClass(cls, null, this);
		}
		return new JClass(cls, makeFrom(parentCls), this);
	}

	private JNode convert(ICodeNodeRef nodeRef) {
		JavaNode javaNode = wrapper.getDecompiler().getJavaNodeByRef(nodeRef);
		return convert(javaNode);
	}

	private JNode convert(JavaNode node) {
		if (node == null) {
			return null;
		}
		if (node instanceof JavaClass) {
			return convert((JavaClass) node);
		}
		if (node instanceof JavaMethod) {
			return new JMethod((JavaMethod) node, makeFrom(node.getDeclaringClass()));
		}
		if (node instanceof JavaField) {
			return new JField((JavaField) node, makeFrom(node.getDeclaringClass()));
		}
		if (node instanceof JavaVariable) {
			JavaVariable javaVar = (JavaVariable) node;
			JMethod jMth = (JMethod) makeFrom(javaVar.getMth());
			return new JVariable(jMth, javaVar);
		}
		if (node instanceof JavaPackage) {
			throw new JadxRuntimeException("Unexpected JPackage (missing from cache): " + node);
		}
		throw new JadxRuntimeException("Unknown type for JavaNode: " + node.getClass());
	}
}
