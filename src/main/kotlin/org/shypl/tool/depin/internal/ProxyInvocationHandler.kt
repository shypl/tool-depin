package org.shypl.tool.depin.internal

import org.shypl.tool.depin.InjectException
import java.lang.reflect.InvocationHandler
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

internal class ProxyInvocationHandler(
	private val typeName: String,
	private val injector: InjectorImpl,
	private val methods: Map<Method, ProxyMethodInvocation>,
) : InvocationHandler {
	
	private val defaultImpls = ConcurrentHashMap<Method, Optional<Method>>()
	
	override fun invoke(proxy: Any, method: Method, args: Array<Any?>?): Any? {
		methods[method]?.let {
			return it.invoke(injector, args ?: emptyArray<Any?>())
		}
		
		when (method.name) {
			"toString" -> return "$typeName\$Proxy"
			"equals"   -> return proxy === args!![0]
			"hashCode" -> return System.identityHashCode(proxy)
		}
		
		if (method.isDefault) {
			return InvocationHandler.invokeDefault(proxy, method, *(args ?: emptyArray()))
		}
		
		val defaultImpl = findDefaultImpl(method)
			?: throw InjectException("Unsupported method '$method'")
		
		try {
			return defaultImpl.invoke(null, proxy, *(args ?: emptyArray()))
		}
		catch (e: InvocationTargetException) {
			throw e.targetException
		}
	}
	
	/**
	 * A Kotlin interface compiled without JVM default methods (`-jvm-default=disable`) keeps method bodies
	 * in static methods of its nested `DefaultImpls` class, taking the receiver as the first argument.
	 */
	private fun findDefaultImpl(method: Method): Method? {
		return defaultImpls.computeIfAbsent(method) {
			val owner = method.declaringClass
			Optional.ofNullable(
				owner.declaredClasses
					.find { it.simpleName == "DefaultImpls" }
					?.methods
					?.find { it.name == method.name && it.parameterTypes.contentEquals(arrayOf(owner, *method.parameterTypes)) }
			)
		}.orElse(null)
	}
}