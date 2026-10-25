package org.shypl.tool.depin.internal

import org.shypl.tool.depin.Bind
import org.shypl.tool.depin.Implementation
import org.shypl.tool.depin.Inject
import org.shypl.tool.depin.InjectException
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import kotlin.reflect.KAnnotatedElement
import kotlin.reflect.KCallable
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.KVisibility
import kotlin.reflect.full.declaredMembers
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.full.primaryConstructor

internal fun <T : Any> createProxyFactory(injector: InjectorImpl, clazz: KClass<T>, methods: Map<Method, ProxyMethodInvocation>): T {
	@Suppress("UNCHECKED_CAST")
	return Proxy.newProxyInstance(clazz.java.classLoader, arrayOf(clazz.java), ProxyInvocationHandler(clazz.qualifiedName!!, injector, methods)) as T
}

internal fun <T : Annotation> KAnnotatedElement.findAnnotationDirect(clazz: KClass<T>): T? {
	@Suppress("UNCHECKED_CAST")
	return annotations.find { clazz.isInstance(it) } as T?
}

internal fun <T : Any> KClass<T>.extractPrimaryConstructor(): KFunction<T> {
	return primaryConstructor
		?: throw InjectException("Class '$this' not have constructor")
}

/**
 * Marks a parameter that must take its default value; such a parameter is left out of `callBy` arguments.
 */
internal object DefaultArgument

internal fun <R> KCallable<R>.callUnwrapped(vararg args: Any?): R {
	try {
		return call(*args)
	}
	catch (e: InvocationTargetException) {
		throw e.targetException
	}
}

internal fun <R> KCallable<R>.callByUnwrapped(args: Map<KParameter, Any?>): R {
	try {
		return callBy(args)
	}
	catch (e: InvocationTargetException) {
		throw e.targetException
	}
}

/**
 * Follows class-level `@Implementation` annotations to the class that is actually produced.
 */
internal fun KClass<*>.resolveImplementation(): KClass<*> {
	var clazz = this
	val visited = mutableSetOf<KClass<*>>()
	while (true) {
		val implementation = clazz.findAnnotation<Implementation>()?.type
			?: return clazz
		if (!implementation.isSubclassOf(clazz)) {
			throw InjectException("Implementation '$implementation' of '$clazz' is not its subtype")
		}
		if (!visited.add(clazz)) {
			throw InjectException("Circular @Implementation of '$this'")
		}
		clazz = implementation
	}
}

internal fun KClass<*>.checkClassInjectable() {
	if (java.isInterface) {
		throw InjectException("Class '$this' is an interface and cannot be instantiated")
	}
	
	if (isAbstract || isSealed) {
		throw InjectException("Class '$this' is abstract and cannot be instantiated")
	}
	
	if (java.isEnum) {
		throw InjectException("Class '$this' is an enum and cannot be instantiated")
	}
	
	if (!(hasAnnotation<Inject>() || hasAnnotation<Bind>())) {
		throw InjectException("Class '$this' is not injectable and cannot be instantiated")
	}
}

internal fun KClass<*>.getSupertypesWithAnnotation(clazz: KClass<out Annotation>): List<KType> {
	return supertypes.filter { t -> t.annotations.any { clazz.isInstance(it) } }
}

internal inline fun <reified T : Annotation> KClass<*>.getSupertypesWithAnnotation() = getSupertypesWithAnnotation(T::class)

internal inline val KClass<*>.publicDeclaredMembers: Collection<KCallable<*>> get() = declaredMembers.filter { it.visibility == KVisibility.PUBLIC }