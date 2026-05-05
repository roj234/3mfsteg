package jor.reflect;

import jor.asm.ClassNode;
import jor.asm.MethodNode;
import jor.asm.Opcodes;
import jor.asm.Parser;
import jor.asm.annotation.Annotation;
import jor.asm.attr.Annotations;
import jor.asm.cp.CstClass;
import jor.asm.insn.CodeWriter;
import jor.asm.type.Type;
import jor.asm.type.TypeHelper;
import jor.collect.*;
import jor.text.CharList;
import jor.util.ArrayCache;
import jor.util.ByteList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 用接口替代反射，虽然看起来和{@link java.lang.invoke.MethodHandle}很相似，其实却是同一个原理 <br>
 * * 但是理论上比MethodHandle快<br>
 * * 而且MethodHandle也不能随便用(不限制权限)啊<br>
 *
 * @author Jor233
 * @since 2021/8/13 20:16
 */
public final class Bypass<T> {
	public static final String MAGIC_ACCESSOR_CLASS = VMInternals.HackMagicAccessor();
	public static final MyBitSet EMPTY_BITS = new MyBitSet(0);

	private final MyHashMap<String, Method> methodByName;
	private final Class<T> itf;
	ClassNode impl;

	// Cast check
	byte flags;
	private static final byte UNCHECKED_CAST = 1, WEAK_REF = 2, INLINE = 4;

	private Bypass(Class<T> itf, boolean checkDuplicate) {
		if (!itf.isInterface()) throw new IllegalArgumentException(itf.getName()+" must be a interface");
		this.itf = itf;
		Method[] methods = itf.getMethods();
		this.methodByName = new MyHashMap<>(methods.length);
		for (Method method : methods) {
			if ((method.getModifiers() & Opcodes.ACC_STATIC) != 0) continue;

			// skip 'internal' methods
			if (("toString".equals(method.getName()) || "clone".equals(method.getName())) && method.getParameterCount() == 0) continue;

			if (methodByName.put(method.getName(), method) != null && checkDuplicate) {
				throw new IllegalArgumentException("方法名重复: '"+method.getName()+"' in "+itf.getName());
			}
		}
		impl = new ClassNode();
		Class<?> caller = ReflectionUtils.getCallerClass(3);
		String clsName = caller.getName().replace('.', '/')+"$Bypass$"+ReflectionUtils.uniqueId();
		String itfClass = itf.getName().replace('.', '/');
		makeHeader(clsName, itfClass, impl);
		//var.putAttr(new AttrString(Attribute.SourceFile, caller.getSimpleName()+".<dynamic>"));
		ClassDefiner.premake(impl);
	}

	public final T build() { return build(ClassDefiner.APP_LOADER); }
	@SuppressWarnings("unchecked")
	public T build(ClassLoader def) {
		if (impl == null) throw new IllegalStateException("Already built");
		methodByName.clear();

		if ((flags&INLINE) != 0) {
			// jdk.internal.vm.annotation.ForceInline
			Annotation annotation = new Annotation("Ljdk/internal/vm/annotation/ForceInline;", Collections.emptyMap());
			for (MethodNode mn : impl.methods) {
				if (mn.name().startsWith("<")) continue;
				mn.addAttribute(new Annotations(true, annotation));
			}
		}

		var data = Parser.toByteArrayShared(impl);
		try {
			return (T) define(def, data);
		} finally {
			impl = null;
		}
	}
	Object define(ClassLoader def, ByteList b) {
		if ((flags&(INLINE|WEAK_REF)) != 0) def = null;

		var klass = def == null
			? ReflectionUtils.defineWeakClass(b)
			: ClassDefiner.defineClass(def, null, b);
		return ClassDefiner.postMake(klass);
	}

	private Method checkExistence(String name) {
		if (name == null) return null;
		Method method = methodByName.remove(name);
		if (method == null) throw new IllegalArgumentException(itf.getName()+'.'+name+" 不存在或已使用!");
		return method;
	}

	/**
	 * @see #construct(Class, String[], List)
	 */
	public final Bypass<T> construct(Class<?> target, String name) {return construct(target, new String[] {name}, null);}
	/**
	 * @see #construct(Class, String[], List)
	 */
	public final Bypass<T> construct(Class<?> target, String name, Class<?>... param) {
		if (param.length == 0) throw new IllegalArgumentException("Wrong call");
		return construct(target, new String[] {name}, Collections.singletonList(param));
	}

	/**
	 * 将target的构造器代理到names方法，按照它们的参数，或fuzzy指定的参数 <br>
	 * <br>
	 * all-object 模式: 输入和输出均为 Object, 当你无法在代码中访问目标类时有奇效<br>
	 * #双重动态<br>
	 * <br>
	 *
	 * @param fuzzy <br>
	 * 当这个值为null: 不使用 all-object 模式 <br>
	 * 当这个值为空列表: 使用 模糊的 all-object 模式 <br>
	 * 当这个值为非空列表 (长度必须等于 names.length): <br>
	 * 对其中值为null的项使用模糊的 all-object 模式 <br>
	 * 否则使用精确的 all-object 模式 <br>
	 */
	public Bypass<T> construct(Class<?> target, String[] names, List<Class<?>[]> fuzzy) throws IllegalArgumentException {
		if (names.length == 0) return this;

		String targetName = target.getName().replace('.', '/');

		Constructor<?>[] constructors = fuzzy == null ? null : target.getDeclaredConstructors();
		for (int i = 0; i < names.length; i++) {
			String name = names[i];
			Method m = methodByName.get(name);
			Constructor<?> c = null;
			if (m == null) throw new IllegalArgumentException(itf.getName()+'.'+name+" 不存在或已使用!");
			if (!m.getReturnType().isAssignableFrom(target)) throw new IllegalArgumentException(itf.getName()+'.'+name+" 的返回值 ("+m.getReturnType().getName()+") 不兼容 "+target.getName());

			Class<?>[] types = m.getParameterTypes();

			try {
				if (fuzzy == null || (!fuzzy.isEmpty() && fuzzy.get(i) != null)) {
					// for exception
					c = target.getDeclaredConstructor(fuzzy == null ? types : (types = fuzzy.get(i)));
				} else {
					// removed: 参数或返回值既不是基本类型又不是Object
					// reason: just cast-able
					toFuzzyMode(types);
					boolean found = false;
					outer:
					for (Constructor<?> cr : constructors) {
						if (cr.getParameterCount() == types.length) {
							Class<?>[] types2 = toFuzzyMode(cr.getParameterTypes());
							for (int j = 0; j < types2.length; j++) {
								if (types2[j] != types[j]) continue outer;
							}
							if (found) {
								throw new IllegalArgumentException(
									"无法为 "+itf.getName()+'.'+name+" 使用模糊模式: 对于指定非基本类型的数量和位置有多个符合的方法\n"+
										"其一: "+TypeHelper.class2asm(c.getParameterTypes(), void.class)+"\n"+
										"其二: "+TypeHelper.class2asm(cr.getParameterTypes(), void.class));
							}
							c = cr;
							found = true;
						}
					}
					if (!found) throw new NoSuchMethodException();
				}
			} catch (NoSuchMethodException e) {
				throw new IllegalArgumentException("无法找到 "+target.getName()+" 的构造器, 参数: "+TypeHelper.class2asm(types, void.class)+", 在报错前已成功"+i+"个");
			}
			methodByName.remove(name);

			types = m.getParameterTypes();
			Class<?>[] constructorArguments = c.getParameterTypes();
			String targetDesc = TypeHelper.class2asm(constructorArguments, void.class);
			String selfDesc = TypeHelper.class2asm(types, m.getReturnType());

			CodeWriter cw = impl.newMethod(Opcodes.ACC_PUBLIC, m.getName(), selfDesc);

			{
				cw.clazz(Opcodes.NEW, targetName);
				cw.insn(Opcodes.DUP);
			}

			int varId = 1;
			for (int j = 0; j < constructorArguments.length; j++) {
				Class<?> param = constructorArguments[j];
				Type type = Type.fromJavaType(param);
				cw.varLoad(type, varId);
				if ((flags&UNCHECKED_CAST) == 0 && !param.isAssignableFrom(types[j]))
					cw.clazz(Opcodes.CHECKCAST, type.getActualClass());
				varId += type.length();
			}
			cw.visitSize(varId+1, varId);

			{
				cw.invoke(Opcodes.INVOKESPECIAL, targetName, "<init>", targetDesc);
			}

			cw.insn(Opcodes.ARETURN);
			cw.finish();
		}

		return this;
	}

	/**
	 * @see #delegate(Class, String[], MyBitSet, String[], List)
	 */
	public final Bypass<T> delegate(Class<?> target, String name) { String[] arr = new String[] {name}; return delegate(target, arr, EMPTY_BITS, arr, null); }
	/**
	 * @see #delegate(Class, String[], MyBitSet, String[], List)
	 */
	public final Bypass<T> delegate(Class<?> target, String... names) {
		if (names.length == 0) throw new IllegalArgumentException("Wrong call");
		return delegate(target, names, EMPTY_BITS, names, null);
	}

	/**
	 * @see #delegate(Class, String[], MyBitSet, String[], List)
	 */
	public final Bypass<T> delegate(Class<?> target, String name, String selfName) { return delegate(target, new String[] {name}, EMPTY_BITS, new String[] {selfName}, null); }
	/**
	 * @see #delegate(Class, String[], MyBitSet, String[], List)
	 */
	public final Bypass<T> delegate(Class<?> target, String[] names, String[] selfNames) { return delegate(target, names, EMPTY_BITS, selfNames, null); }
/**
	 * @see #delegate(Class, String[], MyBitSet, String[], List)
	 */
	public final Bypass<T> delegate_o(Class<?> target, String... names) {
		if (names.length == 0) throw new IllegalArgumentException("Wrong call");
		return delegate(target, names, EMPTY_BITS, names, Collections.emptyList());
	}
	/**
	 * 将target.methodNames方法代理到selfNames，参数从方法获取，或通过fuzzyMode <br>
	 * <br>
	 *
	 * @param flags 当set中对应index项为true时代表直接调用此方法(忽略继承)
	 * @param fuzzyMode : {@link #construct(Class, String[], List)}
	 */
	public Bypass<T> delegate(Class<?> target, String[] methodNames, @Nullable MyBitSet flags, String[] selfNames, List<Class<?>[]> fuzzyMode) throws IllegalArgumentException {
		if (selfNames.length == 0) return this;

		String targetName = target.getName().replace('.', '/');

		Class<?> clazz = target;
		MyHashSet<Method> result = new MyHashSet<>();
		MyHashSet<String> filter = new MyHashSet<>(methodNames);
		while (clazz != null && clazz != Object.class) {
			for (Method method : clazz.getDeclaredMethods()) {
				if (filter.contains(method.getName())) {
					result.add(method);
				}
			}
			clazz = clazz.getSuperclass();
		}
		List<Method> targetMethods = new SimpleList<>(result);
		for (int i = 0; i < selfNames.length; i++) {
			String name = selfNames[i];
			Method selfMethod = methodByName.get(name), targetMethod = null;
			if (selfMethod == null) throw new IllegalArgumentException(itf.getName()+'.'+name+" 不存在或已使用!");

			Class<?>[] types = selfMethod.getParameterTypes();

			int off = 1;
			String targetMethodName = methodNames[i];
			try {
				boolean fuzzy = false;
				if (fuzzyMode != null) {
					if (!fuzzyMode.isEmpty() && fuzzyMode.get(i) != null) {
						types = fuzzyMode.get(i);
						off = 0;
					} else {
						toFuzzyMode(types);
						fuzzy = true;
					}
				}

				int found = -1;
				outer:
				for (int j = 0; j < targetMethods.size(); j++) {
					Method m = targetMethods.get(j);
					// NCI 无法用在静态方法上
					int off1 = (m.getModifiers() & Opcodes.ACC_STATIC) != 0 ? 0 : off;
					if (m.getName().equals(targetMethodName) && m.getParameterCount() == types.length - off1) {
						Class<?>[] types2 = m.getParameterTypes();
						if (fuzzy) toFuzzyMode(types2);

						for (int k = 0; k < types2.length; k++) {
							if (types2[k] != types[k+off1]) {
								continue outer;
							}
						}
						if (off1 == 1 && !types[0].isAssignableFrom(target)) continue;

						if (found != -1) {
							if (!Arrays.equals(m.getParameterTypes(), targetMethod.getParameterTypes())) {
								throw new IllegalArgumentException(
									"无法为 "+itf.getName()+'.'+name+" 使用模糊模式: 对于指定非基本类型的数量和位置有多个符合的方法\n"+
										"其一: "+TypeHelper.class2asm(targetMethod.getParameterTypes(), targetMethod.getReturnType())+"\n"+
										"其二: "+TypeHelper.class2asm(m.getParameterTypes(), m.getReturnType()));
							} else {
								// 继承，却改变了返回值的类型
								// 同参同反不考虑
								m = findSuccessor(m, targetMethod);
							}
						}
						found = j;
						targetMethod = m;
					}
				}
				if (found == -1) throw new NoSuchMethodException();
				targetMethods.remove(found);
			} catch (NoSuchMethodException e) {
				throw new IllegalArgumentException("无法找到指定的方法: "+target.getName()+'.'+targetMethodName+" 参数 "+TypeHelper.class2asm(types, selfMethod.getReturnType())+", 报错前已成功"+i+"个");
			}

			if (!selfMethod.getReturnType().isAssignableFrom(targetMethod.getReturnType()))
				throw new IllegalArgumentException(itf.getName()+'.'+name+" 的返回值 ("+selfMethod.getReturnType().getName()+") 不兼容 "+targetMethod.getReturnType().getName());

			methodByName.remove(name);

			Class<?>[] params = targetMethod.getParameterTypes();
			String targetDesc = TypeHelper.class2asm(params, targetMethod.getReturnType());

			types = selfMethod.getParameterTypes();
			String selfDesc = TypeHelper.class2asm(types, selfMethod.getReturnType());
			CodeWriter cw = impl.newMethod(Opcodes.ACC_PUBLIC, selfNames[i], selfDesc);

			int isStatic = (targetMethod.getModifiers() & Opcodes.ACC_STATIC) != 0 ? 1 : 0;
			int varId = 2 - isStatic;
			boolean useSpecial = flags != null && flags.contains(i);

			if (isStatic == 0) {
				cw.insn(Opcodes.ALOAD_1);
				if ((this.flags&UNCHECKED_CAST) == 0 && !target.isAssignableFrom(types[0])) cw.clazz(Opcodes.CHECKCAST, targetName);
			}

			int j = varId-1;
			for (Class<?> param : params) {
				Type type = Type.fromJavaType(param);
				cw.varLoad(type, varId);
				if ((this.flags&UNCHECKED_CAST) == 0 && !param.isAssignableFrom(types[j++])) // 强制转换再做检查...
					cw.clazz(Opcodes.CHECKCAST, type.getActualClass());
				varId += type.length();
			}

			cw.visitSize(varId == 1 && !selfDesc.endsWith("V") ? 1 : varId, varId);

			{
				if (isStatic != 0) {
					cw.invoke(Opcodes.INVOKESTATIC, targetName, targetMethod.getName(), targetDesc, target.isInterface());
				} else if (target.isInterface()) {
					cw.invokeItf(targetName, targetMethod.getName(), targetDesc);
				} else {
					cw.invoke(useSpecial ? Opcodes.INVOKESPECIAL : Opcodes.INVOKEVIRTUAL, targetName, targetMethod.getName(), targetDesc);
				}
			}

			cw.return_(Type.fromJavaType(targetMethod.getReturnType()));
			cw.finish();
		}
		return this;
	}
	private static Method findSuccessor(Method a, Method b) {
		Class<?> aClass = a.getDeclaringClass();
		Class<?> bClass = b.getDeclaringClass();
		// b instanceof a
		return aClass.isAssignableFrom(bClass) ? b : a;
	}

	/**
	 * @see #access(Class, String[], String[], String[])
	 */
	public final Bypass<T> access(Class<?> target, String[] fields) { return access(target, fields, capitalize(fields, "get"), capitalize(fields, "set")); }
	/**
	 * @see #access(Class, String[], String[], String[])
	 */
	public final Bypass<T> access(Class<?> target, String field, String getter, String setter) { return access(target, new String[] {field}, new String[] {getter}, new String[] {setter}); }

	/**
	 * 把 setter/selfGetterNames 中的方法标记为 target 的 targetFieldNames 的 setter / getter
	 */
	public Bypass<T> access(Class<?> target, String[] targetFieldNames, String[] selfGetterNames, String[] selfSetterNames) throws IllegalArgumentException {
		if (targetFieldNames.length == 0) return this;

		String targetName = target.getName().replace('.', '/');
		Field[] targetFields = new Field[0];
		boolean finished = false;
		Class<?> type = target;
		Field[] result = new Field[targetFieldNames.length];
		ToIntMap<String> filter = ToIntMap.fromArray(targetFieldNames);
		var origClass = type;

		while (type != null && type != Object.class) {
			for (Field field1 : type.getDeclaredFields()) {
				int i1 = filter.removeInt(field1.getName());
				if (i1 >= 0) {
					result[i1] = field1;
					if (filter.isEmpty()) {
						targetFields = result;
						finished = true;
						break;
					}
				}
			}
			if (finished) break;

			type = type.getSuperclass();
		}
		if (!finished) {
			throw new IllegalStateException("未找到某些字段:"+origClass+"."+filter.keySet());
		}

		for (int i = 0; i < targetFieldNames.length; i++) {
			Field field = targetFields[i];
			Type fieldType = Type.fromJavaType(field.getType());

			String name;
			int off = (field.getModifiers() & Opcodes.ACC_STATIC) != 0 ? 0 : 1;
			boolean isStatic = (field.getModifiers() & Opcodes.ACC_STATIC) != 0;

			name = selfGetterNames == null ? null : selfGetterNames[i];
			if (name != null) {
				Method method = methodByName.get(name);
				if (method == null) throw new IllegalArgumentException(itf.getName()+'.'+name+" 不存在或已使用!");
				if (method.getParameterCount() != off) throw new IllegalArgumentException(itf.getName()+'.'+name+" 是个 getter, 不应该有参数, got "+(method.getParameterCount() - off)+'!');
				if (!method.getReturnType().isAssignableFrom(targetFields[i].getType())) {
					throw new IllegalArgumentException(itf.getName()+'.'+name+" 是个 getter, 但是返回值不兼容 "+targetFields[i].getType().getName()+" ("+method.getReturnType().getName()+')');
				}

				methodByName.remove(name);

				Class<?>[] params = isStatic ? ArrayCache.CLASSES : method.getParameterTypes();
				CodeWriter cw = impl.newMethod(Opcodes.ACC_PUBLIC, method.getName(), TypeHelper.class2asm(params, method.getReturnType()));

				{
					int localSize;

					if (isStatic) {
						localSize = 1;
						cw.field(Opcodes.GETSTATIC, targetName, field.getName(), fieldType);
					} else {
						localSize = 2;
						cw.insn(Opcodes.ALOAD_1);
						if ((flags&UNCHECKED_CAST) == 0 && !target.isAssignableFrom(params[0])) cw.clazz(Opcodes.CHECKCAST, targetName);
						cw.field(Opcodes.GETFIELD, targetName, field.getName(), fieldType);
					}
					cw.visitSize(fieldType.length(), localSize);
				}

				cw.return_(fieldType);
				cw.finish();
			}

			name = selfSetterNames == null ? null : selfSetterNames[i];
			if (name != null) {
				Method method = methodByName.get(name);
				if (method == null) throw new IllegalArgumentException(itf.getName()+'.'+name+" 不存在或已使用!");
				if (method.getParameterCount() != off+1) throw new IllegalArgumentException(itf.getName()+'.'+name+" 是个 setter, 只应有1个参数, got "+method.getParameterCount()+'!');
				if (!method.getParameterTypes()[off].isAssignableFrom(targetFields[i].getType())) {
					throw new IllegalArgumentException(itf.getName()+'.'+name+" 是个 setter, 但是参数["+(off+1)+"]不兼容 "+targetFields[i].getType().getName()+" ("+method.getReturnType().getName()+')');
				}
				if (method.getReturnType() != void.class) throw new IllegalArgumentException(itf.getName()+'.'+name+" 是个 setter, 但是它的返回值不是void: "+method.getReturnType().getName());

				methodByName.remove(name);

				Class<?>[] params2 = method.getParameterTypes();
				CodeWriter cw = impl.newMethod(Opcodes.ACC_PUBLIC, method.getName(), TypeHelper.class2asm(params2, void.class));

				{
					// MAI only ignore visibility, not final
					if ((field.getModifiers()& Opcodes.ACC_FINAL) != 0) {
						cw.visitSize(4, isStatic ? 2 : 3);
						// stack = 4
						// local = 2
						cw.field(Opcodes.GETSTATIC, "jor/reflect/Unaligned", "U", "Ljor/reflect/Unaligned;");
						if (isStatic) cw.ldc(new CstClass(targetName));
						else {
							if ((flags&UNCHECKED_CAST) == 0 && !target.isAssignableFrom(params2[0]))
								cw.clazz(Opcodes.CHECKCAST, targetName);
							cw.insn(Opcodes.ALOAD_1);
						}
						cw.ldc(isStatic ? Unaligned.U.staticFieldOffset(field) : Unaligned.U.objectFieldOffset(field));
						cw.varLoad(fieldType, isStatic ? 1 : 2);
						if ((flags&UNCHECKED_CAST) == 0 && !fieldType.isPrimitive() && !field.getType().isAssignableFrom(params2[off]))
							cw.clazz(Opcodes.CHECKCAST, fieldType.getActualClass());
						cw.invoke(Opcodes.INVOKESPECIAL, "jor/reflect/Unaligned", "put"+(fieldType.isPrimitive()?upper(fieldType.toString()):"Object"), "(Ljava/lang/Object;J"+(fieldType.isPrimitive()?fieldType.toDesc():"Ljava/lang/Object;")+")V");
					} else {
						int localSize, stackSize = fieldType.length()+1;

						if (!isStatic) {
							localSize = stackSize+1;
							cw.insn(Opcodes.ALOAD_1);
							if ((flags&UNCHECKED_CAST) == 0 && !target.isAssignableFrom(params2[0]))
								cw.clazz(Opcodes.CHECKCAST, targetName);
						} else {
							localSize = stackSize--;
						}
						cw.visitSize(stackSize, localSize);
						cw.varLoad(fieldType, isStatic ? 1 : 2);
						if ((flags&UNCHECKED_CAST) == 0 && !fieldType.isPrimitive() && !field.getType().isAssignableFrom(params2[off]))
							cw.clazz(Opcodes.CHECKCAST, fieldType.getActualClass());
						cw.field(isStatic ? Opcodes.PUTSTATIC : Opcodes.PUTFIELD, targetName, field.getName(), fieldType);
					}
				}

				cw.insn(Opcodes.RETURN);
				cw.finish();
			}
		}
		return this;
	}
	private static String upper(String s) {
		char[] tmp = new char[s.length()];
		s.getChars(0, s.length(), tmp, 0);
		tmp[0] = Character.toUpperCase(tmp[0]);
		return new String(tmp);
	}


	public static <V> Bypass<V> builder(Class<V> impl) {return new Bypass<>(impl, true);}

	public final Bypass<T> unchecked() { flags |= UNCHECKED_CAST; return this; }
	public final Bypass<T> weak() { flags |= WEAK_REF; return this; }
	public final Bypass<T> inline() { flags |= INLINE; return this; }

	/**
	 * 首字母大写: xx,set => setXxx
	 */
	public static String[] capitalize(String[] orig, String prefix) {
		CharList cl = new CharList();
		String[] dest = new String[orig.length];
		for (int i = 0; i < orig.length; i++) {
			cl.append(prefix).append(orig[i]);
			cl.set(prefix.length(), Character.toUpperCase(cl.charAt(prefix.length())));
			dest[i] = cl.toString();
			cl.clear();
		}
		return dest;
	}

	private static void makeHeader(String selfName, String invokerName, ClassNode clz) {
		clz.version = 52;
		clz.name(selfName.replace('.', '/'));

		clz.parent(MAGIC_ACCESSOR_CLASS);
		clz.addInterface(invokerName.replace('.', '/'));
		clz.modifier = Opcodes.ACC_SUPER | Opcodes.ACC_PUBLIC;
	}

	private static Class<?>[] toFuzzyMode(Class<?>[] params) {
		for (int i = 0; i < params.length; i++) {
			if (!params[i].isPrimitive()) params[i] = Object.class;
		}
		return params;
	}
}