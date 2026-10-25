package org.shypl.tool.depin.internal

import org.shypl.tool.depin.InjectException
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method

internal class ProxyInvocationHandler(
	private val typeName: String,
	private val injector: InjectorImpl,
	private val methods: Map<Method, ProxyMethodInvocation>,
) : InvocationHandler {
	
	override fun invoke(proxy: Any, method: Method, args: Array<Any?>?): Any? {
		var m = methods[method]
		
		if (m == null) {
			when (method.name) {
				"toString" -> return "$typeName\$Proxy"
				"equals"   -> return proxy === args!![0]
				"hashCode" -> return System.identityHashCode(proxy)
			}
			
			if (method.isDefault) {
				return InvocationHandler.invokeDefault(proxy, method, *(args ?: emptyArray()))
			}
			
			m = findCompatible(method)
				?: throw InjectException("Unsupported method '$method'")
		}
		
		return m.invoke(injector, args ?: emptyArray<Any?>())
	}
	
	/**
	 * A safety net for a [Method] that differs from the `javaMethod` of every member.
	 * It is not expected in practice: [java.lang.reflect.Proxy] itself passes the member method with the most specific return type
	 * among methods sharing a name and parameters, e.g. for a covariant override.
	 */
	private fun findCompatible(method: Method): ProxyMethodInvocation? {
		return methods.entries
			.find { (m, _) ->
				m.name == method.name
					&& m.parameterTypes.contentEquals(method.parameterTypes)
					&& method.returnType.isAssignableFrom(m.returnType)
			}
			?.value
	}
}